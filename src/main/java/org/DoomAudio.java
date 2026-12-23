package org;

import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import javax.sound.midi.*;
import javax.sound.sampled.*;

/** Software DMX sound mixer and General MIDI player driven by the virtual audio MMIO device. */
final class DoomAudio implements AutoCloseable {
  static final int MIX_RATE = 44100;
  private static final int CHANNELS = 8;
  private static final int BUFFER_FRAMES = 512;

  record Sfx(short[] pcm, int rate) {}

  private static final class Voice {
    Sfx sfx;
    double pos;
    volatile int leftGain;
    volatile int rightGain;
    volatile boolean active;
  }

  private final Voice[] voices = new Voice[CHANNELS];
  private volatile boolean paused;
  private volatile boolean closed;
  private volatile int musicVolume = 64;
  private volatile boolean hasMusic;
  private SourceDataLine line;
  private Thread mixer;
  private Sequencer sequencer;
  private Synthesizer synthesizer;
  Receiver musicReceiver;

  DoomAudio(boolean openHardware) {
    for (int i = 0; i < CHANNELS; i++) voices[i] = new Voice();
    if (openHardware) startOutput();
  }

  @FunctionalInterface
  interface CheckedOp {
    void run() throws Exception;
  }

  static boolean tryQuietly(CheckedOp op) {
    try {
      op.run();
      return true;
    } catch (Exception ignored) {
      return false;
    }
  }

  static Sfx decodeDmx(byte[] raw) {
    if (raw.length < 8) return null;
    var buf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
    if (Short.toUnsignedInt(buf.getShort(0)) != 3) return null;
    int rate = Short.toUnsignedInt(buf.getShort(2));
    int count = buf.getInt(4);
    if (rate <= 0 || count <= 0) return null;
    int start = 8;
    int samples = Math.min(count, raw.length - 8);
    if (samples > 32) {
      start += 16;
      samples -= 32;
    }
    short[] pcm = new short[samples];
    for (int i = 0; i < samples; i++) pcm[i] = (short) (((raw[start + i] & 255) - 128) << 8);
    return new Sfx(pcm, rate);
  }

  private void startOutput() {
    tryQuietly(() -> {
      var format = new AudioFormat(MIX_RATE, 16, 2, true, false);
      var out = AudioSystem.getSourceDataLine(format);
      out.open(format, BUFFER_FRAMES * 4 * 4);
      out.start();
      line = out;
      mixer = Thread.ofPlatform().daemon().name("Doom Audio").start(this::mixLoop);
    });
    tryQuietly(() -> {
      var synth = MidiSystem.getSynthesizer();
      synth.open();
      var seq = MidiSystem.getSequencer(false);
      seq.open();
      var receiver = synth.getReceiver();
      musicReceiver = new Receiver() {
        @Override
        public void send(MidiMessage message, long timeStamp) {
          if (closed) return;
          if (message instanceof ShortMessage sm && sm.getCommand() == ShortMessage.CONTROL_CHANGE
              && sm.getData1() == 7) {
            byte[] scaled = {(byte) sm.getStatus(), 7, (byte) (sm.getData2() * musicVolume / 127)};
            tryQuietly(() -> receiver.send(new ShortMessage(scaled[0], scaled[1], scaled[2]), timeStamp));
            return;
          }
          receiver.send(message, timeStamp);
        }

        @Override
        public void close() {
          receiver.close();
        }
      };
      seq.getTransmitter().setReceiver(musicReceiver);
      synthesizer = synth;
      sequencer = seq;
    });
  }

  private void mixLoop() {
    byte[] out = new byte[BUFFER_FRAMES * 4];
    while (!closed) {
      mix(out, BUFFER_FRAMES);
      line.write(out, 0, out.length);
    }
  }

  /** Render stereo 16-bit LE PCM samples into {@code out} for {@code frames} frames. */
  void mix(byte[] out, int frames) {
    for (int f = 0; f < frames; f++) {
      int left = 0, right = 0;
      if (!paused) {
        for (Voice v : voices) {
          if (!v.active) continue;
          int idx = (int) v.pos;
          short[] pcm = v.sfx.pcm;
          if (idx >= pcm.length) {
            v.active = false;
            continue;
          }
          int sample = pcm[idx];
          left += sample * v.leftGain >> 15;
          right += sample * v.rightGain >> 15;
          v.pos += (double) v.sfx.rate / MIX_RATE;
        }
      }
      int l = Math.max(-32768, Math.min(32767, left));
      int r = Math.max(-32768, Math.min(32767, right));
      int p = f * 4;
      out[p] = (byte) l;
      out[p + 1] = (byte) (l >> 8);
      out[p + 2] = (byte) r;
      out[p + 3] = (byte) (r >> 8);
    }
  }

  int startSfx(byte[] dmx, int channel, int vol, int sep) {
    if (channel < 0 || channel >= CHANNELS) return 0;
    Sfx sfx = decodeDmx(dmx);
    if (sfx == null) return 0;
    Voice v = voices[channel];
    v.active = false;
    v.sfx = sfx;
    v.pos = 0;
    updateGains(v, vol, sep);
    v.active = true;
    return channel + 1;
  }

  private static void updateGains(Voice v, int vol, int sep) {
    int clampedVol = Math.max(0, Math.min(127, vol));
    int clampedSep = Math.max(0, Math.min(255, sep));
    // Scale to ~0.5 per full-volume centered voice so simultaneous gunfire doesn't clip hard.
    v.leftGain = clampedVol * (255 - clampedSep) * 16384 / (127 * 255);
    v.rightGain = clampedVol * clampedSep * 16384 / (127 * 255);
  }

  void updateSfx(int handle, int vol, int sep) {
    int idx = handle - 1;
    if (idx >= 0 && idx < CHANNELS) updateGains(voices[idx], vol, sep);
  }

  void stopSfx(int handle) {
    int idx = handle - 1;
    if (idx >= 0 && idx < CHANNELS) voices[idx].active = false;
  }

  boolean isSfxPlaying(int handle) {
    int idx = handle - 1;
    return idx >= 0 && idx < CHANNELS && voices[idx].active;
  }

  boolean hasMusic() {
    return hasMusic;
  }

  synchronized void playMusic(byte[] midi, boolean looping) {
    hasMusic = midi.length > 0;
    if (!hasMusic || closed || sequencer == null) return;
    tryQuietly(() -> {
      sequencer.stop();
      sequencer.setSequence(MidiSystem.getSequence(new ByteArrayInputStream(midi)));
      sequencer.setLoopCount(looping ? Sequencer.LOOP_CONTINUOUSLY : 0);
      sequencer.setTickPosition(0);
      applyMusicVolume();
      if (!paused) sequencer.start();
    });
  }

  synchronized void stopMusic() {
    hasMusic = false;
    if (!closed && sequencer != null) sequencer.stop();
  }

  synchronized void setMusicVolume(int vol) {
    musicVolume = Math.max(0, Math.min(127, vol));
    applyMusicVolume();
  }

  private void applyMusicVolume() {
    if (closed || synthesizer == null) return;
    for (var ch : synthesizer.getChannels()) ch.controlChange(7, musicVolume);
  }

  synchronized void setPaused(boolean paused) {
    this.paused = paused;
    if (closed || sequencer == null) return;
    if (paused) sequencer.stop();
    else if (hasMusic) sequencer.start();
  }

  static void joinThread(Thread thread) {
    try {
      thread.join(500);
    } catch (InterruptedException ignored) {
      Thread.currentThread().interrupt();
    }
  }

  @Override
  public void close() {
    closed = true;
    paused = true;
    if (mixer != null) joinThread(mixer);
    if (line != null) line.close();
    synchronized (this) {
      if (sequencer != null) {
        sequencer.close();
        sequencer = null;
      }
      if (musicReceiver != null) {
        musicReceiver.close();
        musicReceiver = null;
      }
      if (synthesizer != null) {
        synthesizer.close();
        synthesizer = null;
      }
    }
  }
}
