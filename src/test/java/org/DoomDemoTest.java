package org;

import static java.awt.event.KeyEvent.*;
import static org.junit.jupiter.api.Assertions.*;

import coreforge.Kernel64;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.math.BigInteger;
import java.nio.*;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DoomDemoTest {
  @Test
  void keyboard(@TempDir Path temp) throws Exception {
    SwingUtilities.invokeAndWait(() -> {
      var demo = new DoomDemo(new Kernel64(), temp, false, null, null);
      try {
        var cpu = new Kernel64();
        var listener = demo.getKeyListeners()[0];
        var press = new KeyEvent(demo, KEY_PRESSED, 0, 0, VK_W, 'w');
        listener.keyPressed(press);
        listener.keyPressed(press);
        listener.keyReleased(new KeyEvent(demo, KEY_RELEASED, 0, 0, VK_W, 'w'));
        demo.input(cpu);
        demo.input(cpu);
        assertEquals(0x1ad, cpu.load(DoomDemo.KEY, 4).intValue());
        cpu.store(DoomDemo.KEY, 4, BigInteger.ZERO);
        demo.input(cpu);
        assertEquals(0xad, cpu.load(DoomDemo.KEY, 4).intValue());
        for (int code : new int[] {VK_S, VK_UP, VK_DOWN, VK_LEFT, VK_RIGHT, VK_A, VK_D,
            VK_CONTROL, VK_SPACE, VK_SHIFT, VK_ESCAPE, VK_ENTER, VK_TAB, VK_BACK_SPACE,
            VK_Y, VK_N, VK_F4})
          demo.key(code, true);
        for (int code = VK_0; code <= VK_9; code++) demo.key(code, true);
        for (var focus : demo.getFocusListeners())
          focus.focusLost(new FocusEvent(demo, FocusEvent.FOCUS_LOST));
        demo.key(VK_W, false);
      } finally {
        demo.window.dispose();
      }
    });
  }

  @Test
  void renderAndLifecycle(@TempDir Path temp) throws Exception {
    // 32-bit legacy mode: write red to pixel (0,0), publish frame 1, and halt with EBREAK.
    var code = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN);
    for (int w : new int[] {0x100000b7, 0x00ff0137, 0x0020a023, 0x100400b7, 0x0010a023, 0x100073})
      code.putInt(w);
    var cpu = (Kernel64) coreforge.Program.load(code.array(), 64, "M", BigInteger.ZERO);
    var snapshots = new AtomicInteger();
    var closedCount = new AtomicInteger();
    DoomDemo[] holder = new DoomDemo[1];
    SwingUtilities.invokeAndWait(() -> {
      holder[0] = new DoomDemo(
          cpu, temp, false, s -> snapshots.incrementAndGet(), closedCount::incrementAndGet);
      holder[0].window.setVisible(true);
    });
    var demo = holder[0];
    var ticks = new AtomicInteger();
    demo.setOnTick(k -> ticks.incrementAndGet());
    demo.withCpu(k -> assertSame(cpu, k));
    try {
      demo.watch(BigInteger.valueOf(DoomDemo.FB_ADDR));
      demo.play();
      assertTrue(ticks.get() >= 1);
      assertFalse(demo.isRunning());
      assertTrue(snapshots.get() >= 1);
      SwingUtilities.invokeAndWait(() -> {
        assertTrue(demo.window.getTitle().contains("EBREAK"));
        var image = new BufferedImage(320, 200, BufferedImage.TYPE_INT_RGB);
        demo.setSize(320, 200);
        var g = image.createGraphics();
        demo.paint(g);
        g.dispose();
        assertEquals(0xffff0000, image.getRGB(0, 0));
      });
    } finally {
      SwingUtilities.invokeAndWait(demo.window::dispose);
      SwingUtilities.invokeAndWait(() -> {});
    }
    assertEquals(1, closedCount.get());

    // 8-bit CMAP256 mode: palette[1] = 0x00ff00, pixel (0,0) = 1, format = 1, frame = 1, EBREAK.
    var idxCpu = (Kernel64) coreforge.Program.load(
        new byte[] {0x73, 0, 0x10, 0}, 64, "M", BigInteger.ZERO);
    idxCpu.store(BigInteger.valueOf(DoomDemo.PALETTE_ADDR + 4), 4, BigInteger.valueOf(0x00ff00));
    idxCpu.store(BigInteger.valueOf(DoomDemo.FB_ADDR), 1, BigInteger.ONE);
    idxCpu.store(DoomDemo.FORMAT, 4, BigInteger.ONE);
    // Use tiny guest program to publish frame 1.
    var idxCode = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN);
    for (int w : new int[] {0x100400b7, 0x00100113, 0x0020a023, 0x100073}) idxCode.putInt(w);
    var idxCpu2 = (Kernel64) coreforge.Program.load(idxCode.array(), 64, "M", BigInteger.ZERO);
    idxCpu2.store(BigInteger.valueOf(DoomDemo.PALETTE_ADDR + 4), 4, BigInteger.valueOf(0x00ff00));
    idxCpu2.store(BigInteger.valueOf(DoomDemo.FB_ADDR), 1, BigInteger.ONE);
    idxCpu2.store(DoomDemo.FORMAT, 4, BigInteger.ONE);
    SwingUtilities.invokeAndWait(() ->
        holder[0] = new DoomDemo(idxCpu2, temp, false, s -> {
          try { Thread.sleep(30); } catch (InterruptedException ignored) {}
        }, null));
    holder[0].play();
    SwingUtilities.invokeAndWait(() -> {
      var image = new BufferedImage(320, 200, BufferedImage.TYPE_INT_RGB);
      holder[0].setSize(320, 200);
      var g = image.createGraphics();
      holder[0].paint(g);
      g.dispose();
      assertEquals(0xff00ff00, image.getRGB(0, 0));
      holder[0].window.dispose();
    });

    // Exercise launch, pause, resume, FPS title update (both 32-bit and 8-bit titles), and close.
    byte[] loopCode = {0x6f, 0, 0, 0};
    var loopCpu = (Kernel64) coreforge.Program.load(loopCode, 64, "M", BigInteger.ZERO);
    loopCpu.store(DoomDemo.FORMAT, 4, BigInteger.ONE);
    var title = new AtomicReference<>("");
    SwingUtilities.invokeAndWait(() ->
        holder[0] = DoomDemo.launch(loopCpu, temp, false, s -> {}, () -> {}));
    var live = holder[0];
    assertTrue(live.isOpen());
    assertTrue(live.isRunning());
    assertNotNull(live.devices());
    live.pause();
    Thread.sleep(40);
    assertFalse(live.isRunning());
    live.resume();
    Thread.sleep(40);
    assertTrue(live.isRunning());
    long deadline = System.nanoTime() + 5_000_000_000L;
    do {
      Thread.sleep(50);
      SwingUtilities.invokeAndWait(() -> title.set(live.window.getTitle()));
    } while (!title.get().contains("8-bit VGA") && System.nanoTime() < deadline);
    assertTrue(title.get().contains("8-bit VGA"));
    live.pause();
    Thread.sleep(30);
    live.close();
    assertFalse(live.isOpen());
    assertFalse(live.isRunning());
    live.resume();

    // 32-bit FPS title check + null onSnapshot EBREAK + close before start.
    var loop32 = (Kernel64) coreforge.Program.load(loopCode, 64, "M", BigInteger.ZERO);
    SwingUtilities.invokeAndWait(() ->
        holder[0] = DoomDemo.launch(loop32, temp, false, null, null));
    var live32 = holder[0];
    deadline = System.nanoTime() + 5_000_000_000L;
    do {
      Thread.sleep(50);
      SwingUtilities.invokeAndWait(() -> title.set(live32.window.getTitle()));
    } while (!title.get().contains("32-bit RGB") && System.nanoTime() < deadline);
    assertTrue(title.get().contains("32-bit RGB"));
    live32.close();

    var ebreakCpu = (Kernel64) coreforge.Program.load(
        new byte[] {0x73, 0, 0x10, 0}, 64, "M", BigInteger.ZERO);
    SwingUtilities.invokeAndWait(() ->
        holder[0] = new DoomDemo(ebreakCpu, temp, false, null, null));
    holder[0].play();
    holder[0].close();

    // High PC / watch address edge cases in captureSnapshot.
    var hiCpu = new Kernel64();
    hiCpu.set(32, BigInteger.ONE.shiftLeft(64).subtract(BigInteger.ONE));
    SwingUtilities.invokeAndWait(() ->
        holder[0] = new DoomDemo(hiCpu, temp, false, null, null));
    holder[0].watch(BigInteger.ONE.shiftLeft(64).subtract(BigInteger.ONE));
    assertEquals(0, holder[0].captureSnapshot("Paused").nextWord());
    holder[0].pause();
    holder[0].close();

    // RuntimeException inside play updates title with Stopped (both null and non-null snapshot).
    var badCpu = new Kernel64();
    badCpu.set(32, BigInteger.ONE);
    SwingUtilities.invokeAndWait(() ->
        holder[0] = new DoomDemo(badCpu, temp, false, null, null));
    holder[0].play();
    SwingUtilities.invokeAndWait(() -> {
      assertTrue(holder[0].window.getTitle().contains("Stopped"));
      holder[0].window.dispose();
    });
    var badStatus = new AtomicReference<>("");
    var badCpu2 = new Kernel64();
    badCpu2.set(32, BigInteger.ONE);
    SwingUtilities.invokeAndWait(() ->
        holder[0] = new DoomDemo(badCpu2, temp, false, s -> badStatus.set(s.status()), null));
    holder[0].play();
    assertTrue(badStatus.get().contains("Stopped"));
    SwingUtilities.invokeAndWait(holder[0].window::dispose);

    // Console log tail on EBREAK (single-line, multi-line, and full 64 KiB buffer).
    var errCpu = (Kernel64) coreforge.Program.load(
        new byte[] {0x73, 0, 0x10, 0}, 64, "M", BigInteger.ZERO);
    byte[] logMsg = "boot ok\n[baremetal] I_Error: boom\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
    for (int i = 0; i < logMsg.length; i++)
      errCpu.store(DoomDemo.CONSOLE.add(BigInteger.valueOf(i)), 1, BigInteger.valueOf(logMsg[i] & 255));
    var errStatus = new AtomicReference<>("");
    SwingUtilities.invokeAndWait(() ->
        holder[0] = new DoomDemo(errCpu, temp, false, s -> errStatus.set(s.status()), null));
    holder[0].play();
    assertEquals("EBREAK • [baremetal] I_Error: boom", errStatus.get());
    SwingUtilities.invokeAndWait(() -> {
      assertTrue(holder[0].window.getTitle().contains("I_Error: boom"));
      holder[0].window.dispose();
    });

    var oneLineCpu = new Kernel64();
    oneLineCpu.store(DoomDemo.CONSOLE, 1, BigInteger.valueOf('X'));
    SwingUtilities.invokeAndWait(() -> holder[0] = new DoomDemo(oneLineCpu, temp, false, null, null));
    assertEquals("X", holder[0].consoleTail());
    SwingUtilities.invokeAndWait(holder[0].window::dispose);

    var fullLogCpu = new Kernel64();
    for (int i = 0; i < 65536; i++)
      fullLogCpu.store(DoomDemo.CONSOLE.add(BigInteger.valueOf(i)), 1, BigInteger.valueOf('A'));
    SwingUtilities.invokeAndWait(() -> holder[0] = new DoomDemo(fullLogCpu, temp, false, null, null));
    assertEquals(65536, holder[0].consoleTail().length());
    SwingUtilities.invokeAndWait(holder[0].window::dispose);
  }
}
