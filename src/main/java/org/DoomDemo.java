package org;

import static java.awt.event.KeyEvent.*;

import coreforge.Batch64;
import coreforge.Kernel64;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import javax.swing.*;

/** Virtual VGA display (8-bit indexed or 32-bit RGB), keyboard, and MMIO devices. */
final class DoomDemo extends JPanel {
  static final int FB_ADDR = 0x10000000;
  static final int PALETTE_ADDR = 0x10010000;
  static final BigInteger FRAME = BigInteger.valueOf(0x10040000);
  static final BigInteger KEY = FRAME.add(BigInteger.valueOf(4));
  static final BigInteger FORMAT = FRAME.add(BigInteger.valueOf(12));
  static final BigInteger CONSOLE = BigInteger.valueOf(0x11000000);
  private static final long SNAPSHOT_NANOS = 66_000_000L;
  private static final String TITLE = "CoreRiscForge • Doom";

  record Snapshot(
      long pc,
      int nextWord,
      int fcsr,
      long retired,
      String status,
      long[] regs,
      long[] floating,
      BigInteger memBase,
      byte[] memBytes) {}

  private final BufferedImage screen = new BufferedImage(320, 200, BufferedImage.TYPE_INT_RGB);
  private final int[] pixels = ((DataBufferInt) screen.getRaster().getDataBuffer()).getData();
  private final int[] palette = new int[256];
  private final ConcurrentLinkedQueue<Integer> events = new ConcurrentLinkedQueue<>();
  private final HashSet<Integer> held = new HashSet<>();
  private final Object runLock = new Object();
  private final Kernel64 cpu;
  private final Batch64 fast;
  private final DoomDevices devices;
  private final Consumer<Snapshot> onSnapshot;
  private final Runnable onClose;
  private volatile BigInteger watchAddress = BigInteger.valueOf(FB_ADDR);
  private volatile Consumer<Kernel64> onTick;
  private volatile DoomCheatSheet cheatSheet;
  private volatile boolean paused;
  private volatile boolean closed;
  private Thread worker;
  final JFrame window = new JFrame(TITLE + " • Loading…");

  DoomDemo(
      Kernel64 cpu,
      Path saveDir,
      boolean openAudio,
      Consumer<Snapshot> onSnapshot,
      Runnable onClose) {
    this.cpu = cpu;
    this.fast = new Batch64(cpu);
    this.devices = new DoomDevices(cpu, saveDir, openAudio);
    cpu.setMmio(devices);
    this.onSnapshot = onSnapshot;
    this.onClose = onClose;
    setPreferredSize(new Dimension(960, 600));
    setBackground(Color.BLACK);
    setFocusable(true);
    setFocusTraversalKeysEnabled(false);
    addKeyListener(new KeyAdapter() {
      public void keyPressed(KeyEvent e) { key(e.getKeyCode(), true); }
      public void keyReleased(KeyEvent e) { key(e.getKeyCode(), false); }
    });
    addFocusListener(new FocusAdapter() {
      public void focusLost(FocusEvent e) {
        events.addAll(held);
        held.clear();
      }
    });
    window.add(this);
    window.add(
        new JLabel(
            "  W/S or ↑/↓ move    A/D strafe    ←/→ turn    Ctrl fire    Space use    Shift run"
                + "    1–7 weapons    Esc menu  "),
        BorderLayout.SOUTH);
    window.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
    window.addWindowListener(new WindowAdapter() {
      public void windowClosed(WindowEvent e) {
        closed = true;
        devices.setPaused(true);
        if (onClose != null) onClose.run();
      }
    });
    window.pack();
    window.setLocationRelativeTo(null);
  }

  static DoomDemo launch(
      Kernel64 cpu,
      Path saveDir,
      boolean openAudio,
      Consumer<Snapshot> onSnapshot,
      Runnable onClose) {
    var demo = new DoomDemo(cpu, saveDir, openAudio, onSnapshot, onClose);
    demo.window.setVisible(true);
    demo.requestFocusInWindow();
    demo.start();
    return demo;
  }

  void start() {
    worker = Thread.ofPlatform().daemon().name("RV64 Doom").start(this::play);
  }

  void watch(BigInteger address) {
    watchAddress = address;
  }

  void setOnTick(Consumer<Kernel64> hook) {
    onTick = hook;
  }

  void setCheatSheet(DoomCheatSheet sheet) {
    cheatSheet = sheet;
  }

  void withCpu(Consumer<Kernel64> action) {
    synchronized (runLock) {
      action.accept(cpu);
    }
  }

  boolean isRunning() {
    return !closed && !paused && cpu.stopReason().isEmpty();
  }

  boolean isOpen() {
    return !closed;
  }

  void pause() {
    paused = true;
    devices.setPaused(true);
    synchronized (runLock) {
      // Wait for the current short batch to finish so the EDT owns cpu exclusively.
    }
  }

  void resume() {
    if (closed) return;
    paused = false;
    devices.setPaused(false);
    synchronized (runLock) {
      runLock.notifyAll();
    }
    window.requestFocus();
    requestFocusInWindow();
  }

  void close() {
    closed = true;
    synchronized (runLock) {
      runLock.notifyAll();
    }
    if (worker != null) DoomAudio.joinThread(worker);
    devices.close();
    SwingUtilities.invokeLater(window::dispose);
  }

  void key(int code, boolean down) {
    int value = switch (code) {
      case VK_W, VK_UP -> 0xad;
      case VK_S, VK_DOWN -> 0xaf;
      case VK_LEFT -> 0xac;
      case VK_RIGHT -> 0xae;
      case VK_A -> 0xa0;
      case VK_D -> 0xa1;
      case VK_CONTROL -> 0xa3;
      case VK_SPACE -> 0xa2;
      case VK_SHIFT -> 0xb6;
      case VK_ESCAPE -> 27;
      case VK_ENTER -> 13;
      case VK_TAB -> 9;
      case VK_BACK_SPACE -> 127;
      case VK_0, VK_1, VK_2, VK_3, VK_4, VK_5, VK_6, VK_7, VK_8, VK_9 -> code;
      case VK_Y -> 'y';
      case VK_N -> 'n';
      default -> 0;
    };
    if (value != 0 && (down ? held.add(value) : held.remove(value)))
      events.add(down ? value | 256 : value);
  }

  void input(Kernel64 target) {
    if (!events.isEmpty() && target.load(KEY, 4).signum() == 0)
      target.store(KEY, 4, BigInteger.valueOf(events.remove()));
  }

  void title(String message) {
    SwingUtilities.invokeLater(() -> window.setTitle(TITLE + " • " + message));
  }

  Snapshot captureSnapshot(String state) {
    long[] regs = new long[32];
    long[] fp = new long[32];
    for (int i = 0; i < 32; i++) {
      regs[i] = cpu.x(i).longValue();
      fp[i] = cpu.floating(i);
    }
    BigInteger pc = cpu.x(32);
    int next = pc.add(BigInteger.valueOf(3)).bitLength() > 64 ? 0 : cpu.load(pc, 4).intValue();
    BigInteger base = watchAddress;
    byte[] bytes = new byte[160];
    BigInteger a = base;
    for (int i = 0; i < bytes.length && a.bitLength() <= 64; i++, a = a.add(BigInteger.ONE))
      bytes[i] = cpu.load(a, 1).byteValue();
    return new Snapshot(pc.longValue(), next, cpu.fcsr(), cpu.retired(), state, regs, fp, base, bytes);
  }

  String consoleTail() {
    byte[] buf = new byte[65536];
    int n = 0;
    while (n < buf.length) {
      int ch = cpu.load(CONSOLE.add(BigInteger.valueOf(n)), 1).intValue();
      if (ch == 0) break;
      buf[n++] = (byte) ch;
    }
    String text = new String(buf, 0, n, StandardCharsets.UTF_8).stripTrailing();
    int nl = text.lastIndexOf('\n');
    return nl >= 0 ? text.substring(nl + 1).strip() : text;
  }

  void play() {
    try {
      int frame = cpu.load(FRAME, 4).intValue(), shown = 0;
      long start = System.nanoTime();
      long lastSnap = 0;
      while (!closed && cpu.stopReason().isEmpty()) {
        int next;
        synchronized (runLock) {
          if (paused) {
            while (paused && !closed) DoomAudio.tryQuietly(() -> runLock.wait(50));
            continue;
          }
          input(cpu);
          var hook = onTick;
          if (hook != null) hook.accept(cpu);
          fast.run(16384);
          next = cpu.load(FRAME, 4).intValue();
          if (next != frame) {
            frame = next;
            boolean indexed = cpu.load(FORMAT, 4).intValue() == 1;
            synchronized (screen) {
              if (indexed) fast.readIndexedPixels(FB_ADDR, PALETTE_ADDR, palette, pixels);
              else fast.readPixels(FB_ADDR, pixels);
            }
            repaint();
            shown++;
          }
          long now = System.nanoTime();
          if (onSnapshot != null && now - lastSnap >= SNAPSHOT_NANOS) {
            lastSnap = now;
            onSnapshot.accept(captureSnapshot("Running"));
            var sheet = cheatSheet;
            if (sheet != null) {
              var state = sheet.capture(cpu);
              SwingUtilities.invokeLater(() -> sheet.applyState(state));
            }
          }
        }
        long now = System.nanoTime();
        if (now - start >= 1_000_000_000L) {
          String mode = cpu.load(FORMAT, 4).intValue() == 1 ? "8-bit VGA" : "32-bit RGB";
          title(shown + " FPS • " + cpu.retired() / 1_000_000 + " M inst • " + mode + " + Audio + Saves");
          shown = 0;
          start = now;
        }
      }
      String reason = cpu.stopReason().isEmpty() ? "Paused" : cpu.stopReason();
      String tail = cpu.stopReason().isEmpty() ? "" : consoleTail();
      String status = tail.isEmpty() ? reason : reason + " • " + tail;
      if (!tail.isEmpty()) System.err.println("[Doom] " + status);
      if (onSnapshot != null) onSnapshot.accept(captureSnapshot(status));
      title(status);
    } catch (RuntimeException e) {
      String status = "Stopped • " + e.getMessage();
      System.err.println("[Doom] " + status);
      e.printStackTrace(System.err);
      if (onSnapshot != null) onSnapshot.accept(captureSnapshot(status));
      title(status);
    } finally {
      devices.close();
    }
  }

  DoomDevices devices() {
    return devices;
  }

  @Override
  protected void paintComponent(Graphics g) {
    super.paintComponent(g);
    var g2 = (Graphics2D) g;
    g2.setRenderingHint(
        RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
    double scale = Math.min(getWidth() / 320.0, getHeight() / 200.0);
    int w = (int) (320 * scale), h = (int) (200 * scale);
    synchronized (screen) {
      g2.drawImage(screen, (getWidth() - w) / 2, (getHeight() - h) / 2, w, h, null);
    }
  }
}
