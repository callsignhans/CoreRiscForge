package org;

import static org.junit.jupiter.api.Assertions.*;

import coreforge.Kernel64;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.sound.midi.MetaMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DoomSupportTest {
  static byte[] sampleDmx() {
    byte[] dmx = new byte[8 + 40];
    var db = ByteBuffer.wrap(dmx).order(ByteOrder.LITTLE_ENDIAN);
    db.putShort(0, (short) 3).putShort(2, (short) 11025).putInt(4, 40);
    for (int i = 8; i < dmx.length; i++) dmx[i] = (byte) 200;
    return dmx;
  }

  static byte[] sampleMidi() {
    return new byte[] {'M', 'T', 'h', 'd', 0, 0, 0, 6, 0, 0, 0, 1, 0, 96,
        'M', 'T', 'r', 'k', 0, 0, 0, 16,
        0, (byte) 0xb0, 7, 100,  // CC7 volume
        0, (byte) 0xb0, 10, 64,  // non-7 CC
        0, (byte) 0xc0, 1,       // non-CC
        0, (byte) 0xff, 0x2f, 0, 0};
  }

  private static void writeBytes(Kernel64 cpu, long addr, byte[] data) {
    for (int i = 0; i < data.length; i++)
      cpu.store(BigInteger.valueOf(addr + i), 1, BigInteger.valueOf(data[i] & 255));
  }

  private static void mmioWrite(Kernel64 cpu, long addr, long value) {
    cpu.store(BigInteger.valueOf(addr), 4, BigInteger.valueOf(value));
  }

  private static int mmioRead(Kernel64 cpu, long addr) {
    return cpu.load(BigInteger.valueOf(addr), 4).intValue();
  }

  @Test
  void storageLifecycle(@TempDir Path temp) throws Exception {
    assertNotNull(DoomStorage.defaultRoot());
    try (var st = new DoomStorage(temp)) {
      assertEquals(DoomStorage.PASSTHROUGH, st.open("doom2.wad", 0));
      assertEquals(DoomStorage.PASSTHROUGH, st.open("./.", 0));
      assertEquals(DoomStorage.PASSTHROUGH, st.open("..", 0));
      assertEquals(DoomStorage.PASSTHROUGH, st.open("", 0));
      assertEquals(-1, st.open("./.savegame/missing.dsg", 0));
      assertEquals(DoomStorage.ENOENT, st.lastErrno);
      assertEquals(DoomStorage.PASSTHROUGH, st.close(3));
      assertEquals(DoomStorage.PASSTHROUGH, st.read(3, new byte[4], 4));
      assertEquals(DoomStorage.PASSTHROUGH, st.write(3, new byte[4], 4));
      assertEquals(DoomStorage.PASSTHROUGH, st.lseek(3, 0, 0));
      assertEquals(DoomStorage.PASSTHROUGH, st.size(3));

      int fd = st.open("./.savegame/temp.dsg", 0x601);
      assertEquals(DoomStorage.FIRST_FD, fd);
      byte[] data = "DOOMSAVE".getBytes(StandardCharsets.US_ASCII);
      assertEquals(8, st.write(fd, data, 8));
      assertEquals(8, st.size(fd));
      assertEquals(0, st.close(fd));

      int app = st.open("temp.dsg", 0x009);
      assertEquals(1, st.write(app, new byte[] {'!'}, 1));
      assertEquals(0, st.close(app));

      int rd = st.open("temp.dsg", 0);
      assertEquals(0, st.lseek(rd, 0, 0));
      assertEquals(4, st.lseek(rd, 4, 1));
      assertEquals(9, st.lseek(rd, 0, 2));
      assertEquals(-1, st.lseek(rd, 0, 99));
      assertEquals(-1, st.lseek(rd, -100, 0));
      assertEquals(0, st.lseek(rd, 0, 0));
      byte[] out = new byte[16];
      assertEquals(9, st.read(rd, out, 16));
      assertEquals("DOOMSAVE!", new String(out, 0, 9, StandardCharsets.US_ASCII));
      assertEquals(0, st.read(rd, out, 16));
      assertEquals(0, st.close(rd));

      assertEquals(0, st.link("./.savegame/temp.dsg", "./.savegame/doomsav0.dsg"));
      assertEquals(-1, st.link("missing", "dst"));
      assertEquals(-1, st.link("..", "dst"));
      assertEquals(-1, st.link("temp.dsg", ".."));
      assertEquals(DoomStorage.PASSTHROUGH, st.close(DoomStorage.FIRST_FD + 99));
      assertEquals(DoomStorage.PASSTHROUGH, st.close(DoomStorage.FIRST_FD));
      assertTrue(st.open("doomsav0.dsg", 0x400) >= DoomStorage.FIRST_FD);
      assertEquals(0, st.close(DoomStorage.FIRST_FD));
      assertTrue(Files.isRegularFile(temp.resolve("doomsav0.dsg")));
      assertEquals(0, st.unlink("temp.dsg"));
      assertEquals(-1, st.unlink("temp.dsg"));
      assertEquals(-1, st.unlink(".."));

      for (int i = 0; i < DoomStorage.MAX_FILES; i++)
        assertTrue(st.open("doomsav0.dsg", 0) >= DoomStorage.FIRST_FD);
      assertEquals(-1, st.open("doomsav0.dsg", 0));
      assertEquals(DoomStorage.EMFILE, st.lastErrno);
    }

    try (var st = new DoomStorage(temp)) {
      Path dir = Files.createDirectory(temp.resolve("dir.dsg"));
      Files.writeString(dir.resolve("child"), "x");
      assertEquals(-1, st.open("dir.dsg", 0x201));
      assertEquals(-1, st.unlink("dir.dsg"));
      Files.writeString(temp.resolve("src.dsg"), "hi");
      assertEquals(-1, st.link("src.dsg", "dir.dsg"));
      int fd = st.open("src.dsg", 0);
      st.open[fd - DoomStorage.FIRST_FD].close();
      assertEquals(-1, st.read(fd, new byte[4], 4));
      assertEquals(-1, st.write(fd, new byte[4], 4));
      assertEquals(-1, st.lseek(fd, 0, 0));
      assertEquals(-1, st.size(fd));
      assertEquals(0, st.close(fd));
    }
  }

  @Test
  void audioMixerAndMidi() throws Exception {
    assertNull(DoomAudio.decodeDmx(new byte[4]));
    assertNull(DoomAudio.decodeDmx(new byte[16]));
    byte[] badDmx = new byte[12];
    ByteBuffer.wrap(badDmx).order(ByteOrder.LITTLE_ENDIAN).putShort(0, (short) 3);
    assertNull(DoomAudio.decodeDmx(badDmx));
    ByteBuffer.wrap(badDmx).order(ByteOrder.LITTLE_ENDIAN).putShort(2, (short) 11025).putInt(4, 0);
    assertNull(DoomAudio.decodeDmx(badDmx));
    byte[] shortDmx = new byte[12];
    ByteBuffer.wrap(shortDmx).order(ByteOrder.LITTLE_ENDIAN)
        .putShort(0, (short) 3).putShort(2, (short) 11025).putInt(4, 4);
    assertEquals(4, DoomAudio.decodeDmx(shortDmx).pcm().length);

    try (var audio = new DoomAudio(false)) {
      byte[] dmx = sampleDmx();
      assertEquals(0, audio.startSfx(dmx, -1, 100, 128));
      assertEquals(0, audio.startSfx(dmx, 8, 100, 128));
      assertEquals(0, audio.startSfx(new byte[4], 0, 100, 128));
      int h = audio.startSfx(dmx, 0, 127, 128);
      assertEquals(1, h);
      assertTrue(audio.isSfxPlaying(h));
      audio.updateSfx(h, 64, 64);
      audio.updateSfx(0, 64, 64);
      audio.updateSfx(99, 64, 64);
      byte[] pcm = new byte[512 * 4];
      audio.mix(pcm, 512);
      audio.setPaused(true);
      audio.mix(pcm, 64);
      audio.setPaused(false);
      audio.mix(pcm, 64);
      audio.stopSfx(h);
      audio.stopSfx(0);
      audio.stopSfx(99);
      assertFalse(audio.isSfxPlaying(h));
      assertFalse(audio.isSfxPlaying(0));
      assertFalse(audio.isSfxPlaying(99));
      audio.playMusic(new byte[0], false);
      assertFalse(audio.hasMusic());
      audio.playMusic(sampleMidi(), true);
      assertTrue(audio.hasMusic());
      audio.setMusicVolume(90);
      audio.stopMusic();
      assertFalse(audio.hasMusic());
    }

    assertFalse(DoomAudio.tryQuietly(() -> { throw new Exception("fail"); }));
    var blocker = new Thread(() -> {
      try { Thread.sleep(2000); } catch (InterruptedException ignored) {}
    });
    blocker.start();
    Thread.currentThread().interrupt();
    DoomAudio.joinThread(blocker);
    assertTrue(Thread.interrupted());
    blocker.interrupt();
    DoomAudio.joinThread(blocker);

    try (var hw = new DoomAudio(true)) {
      hw.musicReceiver.send(new MetaMessage(), 0);
      hw.playMusic(sampleMidi(), true);
      Thread.sleep(40);
      hw.setPaused(true);
      hw.playMusic(sampleMidi(), false);
      hw.setPaused(false);
      hw.stopMusic();
      hw.setPaused(false);
      var rx = hw.musicReceiver;
      hw.close();
      rx.send(new MetaMessage(), 0); // ignored after close
      hw.playMusic(sampleMidi(), false);
      hw.stopMusic();
      hw.setMusicVolume(30);
      hw.setPaused(true);
    }
  }

  @Test
  void mmioDevicesEndToEnd(@TempDir Path temp) throws Exception {
    var cpu = new Kernel64("M");
    try (var dev = new DoomDevices(cpu, temp, false)) {
      cpu.setMmio(dev);
      assertTrue(dev.handles(DoomDevices.AUDIO_BASE));
      assertTrue(dev.handles(DoomDevices.STORE_BASE));
      assertFalse(dev.handles(0x10000000L));

      // Audio MMIO commands 1..8 plus unknown command.
      byte[] dmx = sampleDmx();
      byte[] midi = sampleMidi();
      writeBytes(cpu, 0x1000, dmx);
      writeBytes(cpu, 0x2000, midi);
      mmioWrite(cpu, DoomDevices.AUDIO_BASE + 0x08, 0);
      mmioWrite(cpu, DoomDevices.AUDIO_BASE + 0x0c, 0x1000);
      mmioWrite(cpu, DoomDevices.AUDIO_BASE + 0x10, dmx.length);
      mmioWrite(cpu, DoomDevices.AUDIO_BASE + 0x14, 100 | (128 << 8));
      mmioWrite(cpu, DoomDevices.AUDIO_BASE, 1); // START_SFX
      int handle = mmioRead(cpu, DoomDevices.AUDIO_BASE + 0x04);
      assertEquals(1, handle);
      mmioWrite(cpu, DoomDevices.AUDIO_BASE + 0x08, handle);
      mmioWrite(cpu, DoomDevices.AUDIO_BASE, 4); // IS_PLAYING -> 1
      assertEquals(1, mmioRead(cpu, DoomDevices.AUDIO_BASE + 0x04));
      mmioWrite(cpu, DoomDevices.AUDIO_BASE + 0x0c, 64);
      mmioWrite(cpu, DoomDevices.AUDIO_BASE + 0x10, 64);
      mmioWrite(cpu, DoomDevices.AUDIO_BASE, 3); // UPDATE_SFX
      mmioWrite(cpu, DoomDevices.AUDIO_BASE, 2); // STOP_SFX
      mmioWrite(cpu, DoomDevices.AUDIO_BASE, 4); // IS_PLAYING -> 0
      assertEquals(0, mmioRead(cpu, DoomDevices.AUDIO_BASE + 0x04));
      mmioWrite(cpu, DoomDevices.AUDIO_BASE + 0x08, 0x2000);
      mmioWrite(cpu, DoomDevices.AUDIO_BASE + 0x0c, midi.length);
      mmioWrite(cpu, DoomDevices.AUDIO_BASE + 0x10, 1);
      mmioWrite(cpu, DoomDevices.AUDIO_BASE, 5); // PLAY_MUSIC loop
      mmioWrite(cpu, DoomDevices.AUDIO_BASE + 0x10, 0);
      mmioWrite(cpu, DoomDevices.AUDIO_BASE, 5); // PLAY_MUSIC no loop
      assertTrue(dev.audio().hasMusic());
      mmioWrite(cpu, DoomDevices.AUDIO_BASE + 0x08, 1);
      mmioWrite(cpu, DoomDevices.AUDIO_BASE, 7); // PAUSE
      mmioWrite(cpu, DoomDevices.AUDIO_BASE + 0x08, 0);
      mmioWrite(cpu, DoomDevices.AUDIO_BASE, 7); // RESUME
      mmioWrite(cpu, DoomDevices.AUDIO_BASE + 0x08, 80);
      mmioWrite(cpu, DoomDevices.AUDIO_BASE, 8); // SET_MUSIC_VOL
      mmioWrite(cpu, DoomDevices.AUDIO_BASE, 6); // STOP_MUSIC
      mmioWrite(cpu, DoomDevices.AUDIO_BASE, 99); // unknown no-op

      // Storage MMIO commands 1..8, multi-chunk (>64 KB), errors, passthrough, and 256-char name.
      writeBytes(cpu, 0x3000, "save.dsg\0".getBytes(StandardCharsets.US_ASCII));
      writeBytes(cpu, 0x3100, "copy.dsg\0".getBytes(StandardCharsets.US_ASCII));
      writeBytes(cpu, 0x3200, "nope.dsg\0".getBytes(StandardCharsets.US_ASCII));
      byte[] big = new byte[70000];
      for (int i = 0; i < big.length; i++) big[i] = (byte) (i + 1);
      writeBytes(cpu, 0x10000, big);
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x0c, 0x3200);
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x10, 0);
      mmioWrite(cpu, DoomDevices.STORE_BASE, 1); // missing -> -1 + errno
      assertEquals(-1, mmioRead(cpu, DoomDevices.STORE_BASE + 0x04));
      assertEquals(DoomStorage.ENOENT, mmioRead(cpu, DoomDevices.STORE_BASE + 0x08));
      mmioWrite(cpu, DoomDevices.STORE_BASE, 99); // unknown -> PASSTHROUGH
      assertEquals(DoomStorage.PASSTHROUGH, mmioRead(cpu, DoomDevices.STORE_BASE + 0x04));

      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x0c, 0x3000);
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x10, 0x602); // O_RDWR | O_CREAT | O_TRUNC
      mmioWrite(cpu, DoomDevices.STORE_BASE, 1); // OPEN
      int fd = mmioRead(cpu, DoomDevices.STORE_BASE + 0x04);
      assertEquals(DoomStorage.FIRST_FD, fd);
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x0c, fd);
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x10, 0x10000);
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x14, big.length);
      mmioWrite(cpu, DoomDevices.STORE_BASE, 4); // WRITE multi-chunk
      assertEquals(big.length, mmioRead(cpu, DoomDevices.STORE_BASE + 0x04));
      mmioWrite(cpu, DoomDevices.STORE_BASE, 6); // SIZE
      assertEquals(big.length, mmioRead(cpu, DoomDevices.STORE_BASE + 0x04));
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x10, 0);
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x14, 0);
      mmioWrite(cpu, DoomDevices.STORE_BASE, 5); // LSEEK 0
      assertEquals(0, mmioRead(cpu, DoomDevices.STORE_BASE + 0x04));
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x10, 0x30000);
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x14, big.length + 100);
      mmioWrite(cpu, DoomDevices.STORE_BASE, 3); // READ past EOF (hits n < chunk)
      assertEquals(big.length, mmioRead(cpu, DoomDevices.STORE_BASE + 0x04));
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x14, 16);
      mmioWrite(cpu, DoomDevices.STORE_BASE, 3); // READ at EOF -> 0
      assertEquals(0, mmioRead(cpu, DoomDevices.STORE_BASE + 0x04));
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x14, 0);
      mmioWrite(cpu, DoomDevices.STORE_BASE, 3); // READ 0 bytes
      mmioWrite(cpu, DoomDevices.STORE_BASE, 4); // WRITE 0 bytes
      // Trigger read/write errors on closed channel.
      dev.storage().open[fd - DoomStorage.FIRST_FD].close();
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x14, 4);
      mmioWrite(cpu, DoomDevices.STORE_BASE, 3);
      assertEquals(-1, mmioRead(cpu, DoomDevices.STORE_BASE + 0x04));
      mmioWrite(cpu, DoomDevices.STORE_BASE, 4);
      assertEquals(-1, mmioRead(cpu, DoomDevices.STORE_BASE + 0x04));
      mmioWrite(cpu, DoomDevices.STORE_BASE, 2); // CLOSE
      assertEquals(0, mmioRead(cpu, DoomDevices.STORE_BASE + 0x04));
      // LINK, UNLINK, and 256-byte unterminated filename.
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x0c, 0x3000);
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x10, 0x3100);
      mmioWrite(cpu, DoomDevices.STORE_BASE, 8); // LINK
      assertEquals(0, mmioRead(cpu, DoomDevices.STORE_BASE + 0x04));
      mmioWrite(cpu, DoomDevices.STORE_BASE, 7); // UNLINK
      assertEquals(0, mmioRead(cpu, DoomDevices.STORE_BASE + 0x04));
      byte[] longName = new byte[256];
      java.util.Arrays.fill(longName, (byte) 'a');
      writeBytes(cpu, 0x4000, longName);
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x0c, 0x4000);
      mmioWrite(cpu, DoomDevices.STORE_BASE, 7);
      assertEquals(-1, mmioRead(cpu, DoomDevices.STORE_BASE + 0x04));
      // Verify read-exact-chunk exit (READ len == IO_CHUNK = 65536).
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x0c, 0x3100);
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x10, 0);
      mmioWrite(cpu, DoomDevices.STORE_BASE, 1);
      int fd2 = mmioRead(cpu, DoomDevices.STORE_BASE + 0x04);
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x0c, fd2);
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x10, 0x50000);
      mmioWrite(cpu, DoomDevices.STORE_BASE + 0x14, 65536);
      mmioWrite(cpu, DoomDevices.STORE_BASE, 3);
      assertEquals(65536, mmioRead(cpu, DoomDevices.STORE_BASE + 0x04));
      mmioWrite(cpu, DoomDevices.STORE_BASE, 2);
      // Pause-aware real-time MMIO clock (read-only 32-bit low/high and 64-bit).
      assertTrue(dev.handles(DoomDevices.CLOCK_ADDR));
      long t0 = cpu.load(BigInteger.valueOf(DoomDevices.CLOCK_ADDR), 8).longValue();
      Thread.sleep(20);
      long t1 = mmioRead(cpu, DoomDevices.CLOCK_ADDR) & 0xffffffffL;
      assertEquals(0, mmioRead(cpu, DoomDevices.CLOCK_ADDR + 4));
      assertTrue(t1 >= t0 + 10);
      mmioWrite(cpu, DoomDevices.CLOCK_ADDR, 12345);
      dev.setPaused(true);
      dev.setPaused(true);
      long frozen = cpu.load(BigInteger.valueOf(DoomDevices.CLOCK_ADDR), 8).longValue();
      Thread.sleep(25);
      assertEquals(frozen, cpu.load(BigInteger.valueOf(DoomDevices.CLOCK_ADDR), 8).longValue());
      dev.setPaused(false);
      dev.setPaused(false);
      Thread.sleep(15);
      assertTrue(cpu.load(BigInteger.valueOf(DoomDevices.CLOCK_ADDR), 8).longValue() >= frozen + 5);
    }
  }
}
