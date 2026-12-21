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
          find(panel, "Demo").doClick(0);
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
          find(panel, "Demo").doClick(0);
          panel.flags[5].setSelected(false);
          find(panel, "Reset / Apply").doClick(0);
          panel.advance(1);
          assertTrue(panel.status.getText().contains("Trap"));
          panel.flags[2].setSelected(false);
          find(panel, "Reset / Apply").doClick(0);
          assertTrue(panel.status.getText().contains("requires F"));
          find(panel, "Demo").doClick(0);
          picker.setSelectedFile(new File("examples/demo32.elf"));
          find(panel, "Open ELF / BIN").doClick(0);
          assertEquals(32, panel.cpu.xlen());
          picker.setSelectedFile(new File("examples/missing"));
          find(panel, "Open ELF / BIN").doClick(0);
          assertTrue(panel.status.getText().contains("missing"));
          picker.result = JFileChooser.CANCEL_OPTION;
          find(panel, "Open ELF / BIN").doClick(0);
          assertEquals(32, panel.cpu.xlen());
        });
  }
}
