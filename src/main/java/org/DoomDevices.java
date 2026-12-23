package org;

import coreforge.Kernel;
import coreforge.Kernel64;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/**
 * Memory-mapped virtual Audio ({@code 0x20000000}), monotonic Clock ({@code 0x20000018}), and
 * Persistent Storage ({@code 0x20001000}) devices for bare-metal RV64 Doom. Zero symbol parsing or
 * instruction hooks required.
 */
final class DoomDevices implements Kernel.Mmio, AutoCloseable {
  static final long AUDIO_BASE = 0x20000000L;
  static final long CLOCK_ADDR = AUDIO_BASE + 0x18;
  static final long STORE_BASE = 0x20001000L;
  private static final int IO_CHUNK = 65536;

  private final Kernel64 cpu;
  private final DoomAudio audio;
  private final DoomStorage storage;
  private final int[] audioRegs = new int[6]; // CMD, STAT, ARG0..ARG3
  private final int[] storeRegs = new int[6]; // CMD, STAT, ERRNO, ARG0..ARG2
  private final byte[] ioBuf = new byte[IO_CHUNK];
  private final long startNanos = System.nanoTime();
  private long pausedNanos;
  private long pausedAt;
  private boolean paused;

  DoomDevices(Kernel64 cpu, Path saveDir, boolean openAudio) {
    this.cpu = cpu;
    this.audio = new DoomAudio(openAudio);
    this.storage = new DoomStorage(saveDir);
  }

  @Override
  public boolean handles(long address) {
    return (address & ~0x1fffL) == AUDIO_BASE;
  }

  @Override
  public long read(long address, int bytes) {
    int off = (int) (address & 0x1f);
    if ((address & 0x1000) == 0) {
      if (off == 0x18) return bytes == 8 ? elapsedMillis() : elapsedMillis() & 0xffffffffL;
      if (off == 0x1c) return elapsedMillis() >>> 32;
      return audioRegs[off >>> 2];
    }
    return storeRegs[off >>> 2];
  }

  @Override
  public void write(long address, int bytes, long value) {
    int off = (int) (address & 0x1f);
    int idx = off >>> 2;
    if ((address & 0x1000) == 0) {
      if (idx >= audioRegs.length) return;
      audioRegs[idx] = (int) value;
      if (idx == 0) handleAudio((int) value);
    } else {
      storeRegs[idx] = (int) value;
      if (idx == 0) handleStorage((int) value);
    }
  }

  private void handleAudio(int cmd) {
    switch (cmd) {
      case 1 -> { // START_SFX(channel, ptr, len, vol | sep<<8)
        byte[] dmx = readGuest(audioRegs[3] & 0xffffffffL, audioRegs[4]);
        int packed = audioRegs[5];
        audioRegs[1] = audio.startSfx(dmx, audioRegs[2], packed & 255, packed >>> 8 & 255);
      }
      case 2 -> audio.stopSfx(audioRegs[2]);
      case 3 -> audio.updateSfx(audioRegs[2], audioRegs[3], audioRegs[4]);
      case 4 -> audioRegs[1] = audio.isSfxPlaying(audioRegs[2]) ? 1 : 0;
      case 5 -> audio.playMusic(readGuest(audioRegs[2] & 0xffffffffL, audioRegs[3]), audioRegs[4] != 0);
      case 6 -> audio.stopMusic();
      case 7 -> audio.setPaused(audioRegs[2] != 0);
      case 8 -> audio.setMusicVolume(audioRegs[2]);
    }
  }

  private void handleStorage(int cmd) {
    int res = switch (cmd) {
      case 1 -> storage.open(readGuestCString(storeRegs[3] & 0xffffffffL), storeRegs[4]);
      case 2 -> storage.close(storeRegs[3]);
      case 3 -> readStorage(storeRegs[3], storeRegs[4] & 0xffffffffL, storeRegs[5]);
      case 4 -> writeStorage(storeRegs[3], storeRegs[4] & 0xffffffffL, storeRegs[5]);
      case 5 -> (int) storage.lseek(storeRegs[3], storeRegs[4], storeRegs[5]);
      case 6 -> (int) storage.size(storeRegs[3]);
      case 7 -> storage.unlink(readGuestCString(storeRegs[3] & 0xffffffffL));
      case 8 -> storage.link(
          readGuestCString(storeRegs[3] & 0xffffffffL),
          readGuestCString(storeRegs[4] & 0xffffffffL));
      default -> DoomStorage.PASSTHROUGH;
    };
    storeRegs[1] = res;
    if (res < 0 && res != DoomStorage.PASSTHROUGH) storeRegs[2] = storage.lastErrno;
  }

  private int readStorage(int fd, long dst, int len) {
    int total = 0;
    while (total < len) {
      int chunk = Math.min(IO_CHUNK, len - total);
      int n = storage.read(fd, ioBuf, chunk);
      if (n < 0) return n;
      if (n == 0) break;
      writeGuest(dst + total, ioBuf, n);
      total += n;
      if (n < chunk) break;
    }
    return total;
  }

  private int writeStorage(int fd, long src, int len) {
    int total = 0;
    while (total < len) {
      int chunk = Math.min(IO_CHUNK, len - total);
      readGuestInto(src + total, ioBuf, chunk);
      int n = storage.write(fd, ioBuf, chunk);
      if (n < 0) return n;
      total += n;
    }
    return total;
  }

  private byte[] readGuest(long addr, int len) {
    byte[] out = new byte[Math.max(0, len)];
    readGuestInto(addr, out, out.length);
    return out;
  }

  private void readGuestInto(long addr, byte[] dst, int len) {
    for (int i = 0; i < len; ) {
      int n = Math.min(8, len - i);
      long word = cpu.load(BigInteger.valueOf(addr + i), n).longValue();
      for (int j = 0; j < n; j++) dst[i + j] = (byte) (word >>> (j * 8));
      i += n;
    }
  }

  private void writeGuest(long addr, byte[] src, int len) {
    for (int i = 0; i < len; ) {
      int n = Math.min(8, len - i);
      long word = 0;
      for (int j = 0; j < n; j++) word |= (src[i + j] & 255L) << (j * 8);
      cpu.store(BigInteger.valueOf(addr + i), n, BigInteger.valueOf(word));
      i += n;
    }
  }

  private String readGuestCString(long addr) {
    byte[] raw = new byte[256];
    int n = 0;
    while (n < raw.length) {
      int ch = cpu.load(BigInteger.valueOf(addr + n), 1).intValue();
      if (ch == 0) break;
      raw[n++] = (byte) ch;
    }
    return new String(raw, 0, n, StandardCharsets.US_ASCII);
  }

  synchronized long elapsedMillis() {
    long now = paused ? pausedAt : System.nanoTime();
    return (now - startNanos - pausedNanos) / 1_000_000L;
  }

  synchronized void setPaused(boolean paused) {
    if (this.paused != paused) {
      long now = System.nanoTime();
      if (paused) pausedAt = now;
      else pausedNanos += now - pausedAt;
      this.paused = paused;
    }
    audio.setPaused(paused);
  }

  DoomAudio audio() {
    return audio;
  }

  DoomStorage storage() {
    return storage;
  }

  @Override
  public void close() {
    cpu.setMmio(null);
    audio.close();
    storage.close();
  }
}
