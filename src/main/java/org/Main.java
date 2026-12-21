package org;

import coreforge.Decoder;
import coreforge.Kernel32;
import java.nio.ByteBuffer;
import java.util.ArrayList;

/** Runs a decoding and execution demonstration for an ADD instruction. */
public class Main {
  public Main() {}

  /** Open the debugger on the Swing event thread. */
  public static void main(String[] args) {
    if (java.util.Arrays.asList(args).contains("--demo")) {
      benchmark(args);
      return;
    }
    javax.swing.SwingUtilities.invokeLater(
        () -> {
          var window = new javax.swing.JFrame("CoreRiscForge");
          window.setContentPane(new Debugger(new javax.swing.JFileChooser()));
          window.setDefaultCloseOperation(javax.swing.JFrame.EXIT_ON_CLOSE);
          window.pack();
          window.setLocationRelativeTo(null);
          window.setVisible(true);
        });
  }

  /**
   * Decodes and executes a sample ADD instruction 100,000 times.
   *
   * @param args command-line arguments, currently unused
   */
  static void benchmark(String[] args) {
    Kernel32 kernel32 = new Kernel32();
    var packs = new ArrayList<String>();
    packs.add("RV32I");
    packs.add("RV64I");
    var decoder = new Decoder<>(kernel32, packs);

    int value = 0x007302B3;
    byte[] bytes = ByteBuffer.allocate(4).putInt(value).array();
    var res = decoder.parse(bytes);
    for (int i = 0; i < 100000; i++) {
      res = decoder.parse(bytes);
      res.startPrecondition();
      res.startAction();
    }
  }
}
