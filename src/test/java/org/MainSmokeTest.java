package org;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.*;
import java.io.File;
import javax.swing.*;
import org.junit.jupiter.api.Test;

class MainSmokeTest {
  @Test
  void constructsAndRunsMain() throws Exception {
    assertNotNull(new Main());
    Main.main(new String[] {"--demo"});
    assertDoesNotThrow(() -> Main.main(new String[0]));
    SwingUtilities.invokeAndWait(
        () -> {
          for (Window w : Window.getWindows())
            if (w instanceof JFrame f && f.getContentPane() instanceof Debugger debug) {
              try {
                assertTrue(f.isVisible());
                assertEquals(64, debug.cpu.xlen());
              } finally {
                f.dispose();
              }
            }
        });
  }

  static class Picker extends JFileChooser {
    int result = APPROVE_OPTION;

    public int showOpenDialog(Component parent) {
      return result;
    }
  }

  private JButton find(Container panel, String label) {
    for (Component c : panel.getComponents()) {
      if (c instanceof JButton b && label.equals(b.getText())) return b;
      if (c instanceof Container child) {
        var button = find(child, label);
        if (button != null) return button;
      }
    }
    return null;
  }

  @Test
  void interact() throws Exception {
    SwingUtilities.invokeAndWait(
        () -> {
          var picker = new Picker();
          var panel = new Debugger(picker);
          assertThrows(
              java.io.UncheckedIOException.class,
              () ->
                  panel.readDemo(
                      new java.io.InputStream() {
                        public int read() throws java.io.IOException {
                          throw new java.io.IOException("bad resource");
                        }
                      }));
          panel.cpu.set(
              32, java.math.BigInteger.ONE.shiftLeft(64).subtract(java.math.BigInteger.ONE));
          panel.cpu.set(1, java.math.BigInteger.ONE.negate());
          panel.address.setText("ffffffffffffffff");
          panel.advance(0);
          assertTrue(panel.pc.getText().contains("—"));
          panel.address.setText("400");
          find(panel, "Reset / Apply").doClick(0);
          find(panel, "Step").doClick(0);
          assertEquals(1, panel.cpu.retired());
          find(panel, "Run").doClick(0);
          assertTrue(panel.timer.isRunning());
          panel.advance(1);
          assertTrue(panel.status.getText().contains("Running"));
          find(panel, "Pause").doClick(0);
          assertFalse(panel.timer.isRunning());
          panel.timer.getActionListeners()[0].actionPerformed(null);
          assertTrue(panel.status.getText().contains("EBREAK"));
          assertTrue(panel.memory.getText().contains("00000400     31"));
          find(panel, "PC").doClick(0);
          assertEquals(panel.cpu.x(32).toString(16), panel.address.getText());
          panel.address.setText("invalid");
          panel.address.postActionEvent();
          assertTrue(panel.memory.getText().contains("Invalid"));
          panel.flags[5].setSelected(false);
          find(panel, "Reset / Apply").doClick(0);
          panel.advance(1);
          assertTrue(panel.status.getText().contains("Trap"));
          panel.flags[2].setSelected(false);
          find(panel, "Reset / Apply").doClick(0);
          assertTrue(panel.status.getText().contains("requires F"));
          panel.flags[2].setSelected(true);
          panel.flags[5].setSelected(true);
          picker.setSelectedFile(new File("examples/demo32.elf"));
          find(panel, "Open ELF / BIN").doClick(0);
          assertEquals(32, panel.cpu.xlen());
          picker.setSelectedFile(new File("examples/missing"));
          find(panel, "Open ELF / BIN").doClick(0);
          assertTrue(panel.status.getText().contains("missing"));
          picker.result = JFileChooser.CANCEL_OPTION;
          find(panel, "Open ELF / BIN").doClick(0);
          assertEquals(32, panel.cpu.xlen());
          panel.doomPath = java.nio.file.Path.of("examples/missing");
          find(panel, "Doom").doClick(0);
          picker.result = Picker.APPROVE_OPTION;
          picker.setSelectedFile(new File("examples/demo32.elf"));
          find(panel, "Doom").doClick(0);
          assertTrue(panel.status.getText().contains("Expected RV64"));
          panel.doomPath = java.nio.file.Path.of("examples/missing");
          picker.setSelectedFile(new File("examples/demo64.elf"));
          find(panel, "Doom").doClick(0);
          assertNotNull(panel.session);
          find(panel, "PC").doClick(0); // while running
          find(panel, "View").doClick(0);
          find(panel, "Pause").doClick(0);
          panel.applySnapshot(new DoomDemo.Snapshot(0, 0, 0, 0, "Running", new long[32], new long[32],
              java.math.BigInteger.ZERO, new byte[160])); // ignored while paused
          panel.applySnapshot(new DoomDemo.Snapshot(0, 0, 0, 0, "EBREAK • test", new long[32], new long[32],
              java.math.BigInteger.ZERO, new byte[160])); // final halt status still shown while paused
          assertTrue(panel.status.getText().contains("EBREAK • test"));
          find(panel, "PC").doClick(0); // while paused
          find(panel, "Run").doClick(0);
          panel.applySnapshot(panel.session.captureSnapshot("Running"));
          // High PC (>= 2^63), memBase at 2^64-1, and NaN-boxed float in snapshot.
          var regs = new long[32];
          var fp = new long[32];
          fp[0] = 0xffffffff3f800000L;
          panel.applySnapshot(new DoomDemo.Snapshot(-1L, 0, 0, 1, "Running", regs, fp,
              java.math.BigInteger.ONE.shiftLeft(64).subtract(java.math.BigInteger.ONE), new byte[160]));
          var closedSession = panel.session;
          closedSession.close();
          panel.applySnapshot(new DoomDemo.Snapshot(0, 0, 0, 0, "EBREAK", regs, fp,
              java.math.BigInteger.ZERO, new byte[160])); // ignored while closed
          try {
            Thread.sleep(30);
          } catch (InterruptedException ignored) {
          }
          find(panel, "Run").doClick(0); // session exists but closed
          find(panel, "Doom").doClick(0);
          try {
            Thread.sleep(80);
          } catch (InterruptedException ignored) {
          }
          panel.session.window.dispose(); // triggers windowClosed while session != null
          var extra = new JFrame[1];
          for (Window w : Window.getWindows())
            if (w instanceof JFrame f && f.getTitle().contains("Doom")) extra[0] = f;
          if (extra[0] != null) extra[0].dispose();
          panel.applySnapshot(new DoomDemo.Snapshot(0, 0, 0, 0, "Paused", regs, fp,
              java.math.BigInteger.ZERO, new byte[160]));
          File unreadable = null;
          try {
            unreadable = File.createTempFile("doom-unreadable", ".elf");
            unreadable.setReadable(false);
            panel.doomPath = unreadable.toPath();
            find(panel, "Doom").doClick(0);
            assertTrue(panel.status.getText().contains("Load failed"));
          } catch (java.io.IOException e) {
            fail(e);
          } finally {
            if (unreadable != null) {
              unreadable.setReadable(true);
              unreadable.delete();
            }
          }
          for (Window w : Window.getWindows())
            if (w instanceof JFrame f && f.getTitle().contains("Doom")) f.dispose();
        });
    SwingUtilities.invokeAndWait(() -> {});
    SwingUtilities.invokeAndWait(() -> {});
  }

  @Test
  void doomSessionCallbacks(@org.junit.jupiter.api.io.TempDir java.nio.file.Path temp)
      throws Exception {
    var loop = temp.resolve("loop.bin");
    java.nio.file.Files.write(loop, new byte[] {0x6f, 0, 0, 0});
    var holder = new Debugger[1];
    SwingUtilities.invokeAndWait(() -> {
      var panel = new Debugger(new Picker());
      holder[0] = panel;
      panel.doomPath = loop;
      find(panel, "Doom").doClick(0);
    });
    var panel = holder[0];
    // Wait for background DoomDemo worker to publish a live snapshot and flush it onto the EDT.
    Thread.sleep(100);
    SwingUtilities.invokeAndWait(() -> {});
    SwingUtilities.invokeAndWait(() -> {
      assertNotNull(panel.session);
      assertTrue(panel.session.isRunning());
      panel.applySnapshot(panel.session.captureSnapshot("Running"));
      assertNotNull(panel.cheatSheet);
      var sheet = panel.cheatSheet;
      // Verify hex/signed parsing and lag-free DoomCheatSheet (running + paused + unchanged skip).
      assertEquals(0x100, DoomCheatSheet.parseInt("0x100"));
      assertEquals(0x100, DoomCheatSheet.parseInt("0X100"));
      assertEquals(-0x10, DoomCheatSheet.parseInt("-0x10"));
      assertEquals(-0x10, DoomCheatSheet.parseInt("-0X10"));
      assertEquals(200, DoomCheatSheet.parseInt(" 200 "));
      find(sheet.getContentPane(), "Write").doClick(0);
      assertTrue(sheet.info.getText().contains("Select a row"));
      panel.session.withCpu(sheet::capture);
      sheet.applyState(sheet.capture(panel.cpu)); // initial populate
      sheet.applyState(sheet.capture(panel.cpu)); // unchanged skip
      sheet.table.getSelectionModel().setValueIsAdjusting(true);
      sheet.table.setRowSelectionInterval(2, 2); // live mo->hp while mo == 0 ("—")
      sheet.table.getSelectionModel().setValueIsAdjusting(false);
      find(sheet.getContentPane(), "Write").doClick(0);
      assertTrue(sheet.info.getText().contains("unavailable"));
      panel.session.withCpu(k -> {
        k.store(java.math.BigInteger.valueOf(0x01c0d720L), 8,
            java.math.BigInteger.valueOf(0x02000000L));
        sheet.applyState(sheet.capture(k));
      });
      sheet.table.setRowSelectionInterval(0, 0);
      sheet.table.setRowSelectionInterval(2, 2);
      sheet.valueField.setText("bad");
      find(sheet.getContentPane(), "Write").doClick(0);
      assertTrue(sheet.info.getText().contains("Invalid"));
      sheet.valueField.setText("200");
      find(sheet.getContentPane(), "Write").doClick(0); // queued while running
      panel.session.pause();
      sheet.valueField.setText("250");
      find(sheet.getContentPane(), "Freeze").doClick(0); // applied immediately while paused
      assertEquals("YES", sheet.model.getValueAt(2, 3));
      assertEquals(250L, DoomCheatSheet.read(panel.cpu, 0x020000a4L, 4));
      find(sheet.getContentPane(), "Freeze").doClick(0); // unfreeze
      assertEquals("", sheet.model.getValueAt(2, 3));
      panel.session.resume();
      sheet.table.clearSelection();
      sheet.dispose();
      panel.cheatSheet = null;
      panel.applySnapshot(panel.session.captureSnapshot("Running"));
      var old = panel.session;
      find(panel, "Doom").doClick(0); // launch replacement session while old window closes
      old.window.dispose();
    });
    SwingUtilities.invokeAndWait(() -> {});
    SwingUtilities.invokeAndWait(() -> panel.session.window.dispose());
    SwingUtilities.invokeAndWait(() -> {});
    SwingUtilities.invokeAndWait(() -> {});
    assertNull(panel.session);
    assertNull(panel.cheatSheet);
  }
}
