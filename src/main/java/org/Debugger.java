package org;

import coreforge.*;
import java.awt.*;
import java.io.*;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

/** Interactive single-hart debugger. All mutations occur on the Swing event thread. */
final class Debugger extends JPanel {
  private static final String[] ABI =
      "zero ra sp gp tp t0 t1 t2 s0 s1 a0 a1 a2 a3 a4 a5 a6 a7 s2 s3 s4 s5 s6 s7 s8 s9 s10 s11 t3 t4 t5 t6"
          .split(" ");
  private static final Color INK = new Color(22, 42, 63), TEAL = new Color(0, 104, 99);
  private static final Font MONO = new Font(Font.MONOSPACED, Font.PLAIN, 13);
  final JComboBox<Integer> width = new JComboBox<>(new Integer[] {32, 64, 128});
  final JTextField base = new JTextField("0", 7), address = new JTextField("400", 13);
  final JCheckBox[] flags = new JCheckBox[6];
  final JLabel status = new JLabel(), pc = new JLabel();
  private final DefaultTableModel integers =
      new DefaultTableModel(new String[] {"Register", "Hex", "Signed"}, 32);
  private final DefaultTableModel floating =
      new DefaultTableModel(new String[] {"Register", "Bits", "Value"}, 32);
  final JTextArea memory = new JTextArea(16, 39);
  private final JFileChooser chooser;
  private byte[] image;
  private String name;
  private long lastPc;
  Kernel<?> cpu;
  DoomDemo session;
  DoomCheatSheet cheatSheet;
  final Timer timer = new Timer(35, e -> advance(500));

  Debugger(JFileChooser chooser) {
    super(new BorderLayout(8, 8));
    this.chooser = chooser;
    setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
    setPreferredSize(new Dimension(1120, 730));
    JPanel top = new JPanel(new GridLayout(3, 1));
    JPanel config = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
    config.add(new JLabel("Raw RV"));
    config.add(width);
    config.add(new JLabel("Base 0x"));
    config.add(base);
    for (int i = 0; i < 6; i++)
      config.add(flags[i] = new JCheckBox("MAFDBC".substring(i, i + 1), true));
    button(config, "Open ELF / BIN", () -> { stopSession(); open(); });
    button(config, "Doom", this::doom);
    button(config, "Reset / Apply", () -> { stopSession(); install(name, image); });
    top.add(config);
    JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
    button(controls, "Step", () -> advance(1));
    button(controls, "Run", () -> {
      if (session != null && session.isOpen()) session.resume();
      else timer.start();
    });
    button(controls, "Pause", this::refresh);
    pc.setFont(MONO.deriveFont(Font.BOLD));
    pc.setForeground(INK);
    controls.add(pc);
    top.add(controls);
    status.setForeground(TEAL);
    top.add(status);
    add(top, BorderLayout.NORTH);
    var tabs = new JTabbedPane();
    tabs.addTab("Integer", table(integers));
    tabs.addTab("Floating point", table(floating));
    var right = new JPanel(new BorderLayout());
    var search = new JPanel(new FlowLayout(FlowLayout.LEFT));
    search.add(new JLabel("Memory 0x"));
    search.add(address);
    button(search, "View", this::showMemory, false);
    button(search, "PC", () -> {
      BigInteger current = session != null && session.isRunning()
          ? unsigned64(lastPc)
          : cpu.x(32);
      address.setText(current.toString(16));
      showMemory();
    }, false);
    address.addActionListener(e -> showMemory());
    right.add(search, BorderLayout.NORTH);
    memory.setEditable(false);
    memory.setBackground(INK);
    memory.setForeground(new Color(203, 246, 236));
    memory.setFont(MONO);
    memory.setMargin(new Insets(12, 12, 12, 12));
    right.add(new JScrollPane(memory));
    var split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, tabs, right);
    split.setResizeWeight(.56);
    split.setDividerLocation(595);
    add(split);
    add(
        new JLabel(
            "Demo  •  Run to EBREAK     x12 = 42     x15 = 84     [0x400] = 31 hex (49 decimal)"),
        BorderLayout.SOUTH);
    demo();
  }

  private JScrollPane table(DefaultTableModel model) {
    var table = new JTable(model);
    table.setDefaultEditor(Object.class, null);
    table.setFont(MONO);
    table.setRowHeight(23);
    table.getColumnModel().getColumn(0).setPreferredWidth(85);
    table.getColumnModel().getColumn(1).setPreferredWidth(275);
    table.getColumnModel().getColumn(2).setPreferredWidth(190);
    table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
    return new JScrollPane(table);
  }

  private void button(JPanel panel, String label, Runnable task) {
    button(panel, label, task, true);
  }

  private void button(JPanel panel, String label, Runnable task, boolean halt) {
    var button = new JButton(label);
    button.addActionListener(e -> {
      if (halt) {
        timer.stop();
        if (session != null && !"Run".equals(label)) session.pause();
      }
      task.run();
    });
    panel.add(button);
  }

  private static BigInteger unsigned64(long value) {
    BigInteger out = BigInteger.valueOf(value);
    return value < 0 ? out.add(BigInteger.ONE.shiftLeft(64)) : out;
  }

  Path doomPath = Path.of(System.getProperty("user.home"), "Downloads", "doom-rv64-baremetal.elf");

  void closeCheatSheet() {
    if (cheatSheet != null) {
      cheatSheet.dispose();
      cheatSheet = null;
    }
  }

  void stopSession() {
    closeCheatSheet();
    if (session != null) {
      var active = session;
      session = null;
      active.close();
    }
  }

  private void doom() {
    stopSession();
    if (!Files.isRegularFile(doomPath)) {
      if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
      doomPath = chooser.getSelectedFile().toPath();
    }
    try {
      byte[] data = Files.readAllBytes(doomPath);
      flags[0].setSelected(true);
      for (int i = 1; i < 6; i++) flags[i].setSelected(false);
      base.setText("0");
      address.setText("10000000");
      install(doomPath.getFileName().toString(), data);
      if (!(cpu instanceof Kernel64 k64)) {
        status.setText("Load failed • Expected RV64 Doom ELF");
        return;
      }
      var active = DoomDemo.launch(
          k64,
          DoomStorage.defaultRoot(),
          true,
          snapshot -> SwingUtilities.invokeLater(() -> applySnapshot(snapshot)),
          () -> SwingUtilities.invokeLater(() -> {
            if (session != null && !session.isOpen()) {
              closeCheatSheet();
              session = null;
              refresh();
            }
          }));
      var sheet = new DoomCheatSheet(active, hex -> {
        address.setText(hex);
        showMemory();
      });
      active.setOnTick(sheet::tick);
      active.setCheatSheet(sheet);
      active.watch(hex(address));
      session = active;
      sheet.setLocation(active.window.getX() + active.window.getWidth() + 12, active.window.getY());
      sheet.setVisible(true);
      cheatSheet = sheet;
    } catch (IOException ex) {
      status.setText("Load failed • " + ex.getMessage());
    }
  }

  void applySnapshot(DoomDemo.Snapshot s) {
    if (session == null || !session.isOpen() || !session.isRunning() && "Running".equals(s.status()))
      return;
    lastPc = s.pc();
    BigInteger current = unsigned64(s.pc());
    String next = current.add(BigInteger.valueOf(3)).bitLength() > 64
        ? "—"
        : String.format("%08x", s.nextWord());
    pc.setText(
        " PC 0x" + current.toString(16) + "   Next 4B " + next + "   FCSR "
            + String.format("%02x", s.fcsr()) + "   Steps " + s.retired());
    status.setText(name + "    RV64I" + cpu.extensions() + "    " + s.status());
    for (int i = 0; i < 32; i++) {
      long v = s.regs()[i];
      integers.setValueAt("x" + i + " " + ABI[i], i, 0);
      integers.setValueAt(String.format("%016x", v), i, 1);
      integers.setValueAt(v, i, 2);
      long bits = s.floating()[i];
      floating.setValueAt("f" + i, i, 0);
      floating.setValueAt(String.format("%016x", bits), i, 1);
      floating.setValueAt(
          bits >>> 32 == 0xffffffffL
              ? Float.intBitsToFloat((int) bits)
              : Double.longBitsToDouble(bits),
          i,
          2);
    }
    var out = new StringBuilder("Address      +0 +1 +2 +3  +4 +5 +6 +7\n\n");
    BigInteger a = s.memBase();
    byte[] bytes = s.memBytes();
    for (int row = 0, idx = 0; row < 20 && a.bitLength() <= 64; row++) {
      out.append(String.format("%08x     ", a));
      for (int i = 0; i < 8 && a.bitLength() <= 64; i++, a = a.add(BigInteger.ONE), idx++)
        out.append(String.format(i == 4 ? " %02x " : "%02x ", bytes[idx] & 255));
      out.append("\n");
    }
    memory.setText(out.toString());
    memory.setCaretPosition(0);
  }

  private void demo() {
    for (var flag : flags) flag.setSelected(true);
    base.setText("0");
    address.setText("400");
    readDemo(getClass().getResourceAsStream("/demo64.elf"));
  }

  void readDemo(InputStream resource) {
    try (var input = resource) {
      install("demo64.elf", input.readAllBytes());
    } catch (IOException ex) {
      throw new UncheckedIOException(ex);
    }
  }

  private void open() {
    if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
    File file = chooser.getSelectedFile();
    try {
      install(file.getName(), Files.readAllBytes(file.toPath()));
    } catch (IOException ex) {
      status.setText(ex.getMessage());
    }
  }

  private BigInteger hex(JTextField field) {
    return new BigInteger(field.getText().strip().replaceFirst("^0[xX]", ""), 16);
  }

  private void install(String title, byte[] data) {
    String packs = "";
    for (var flag : flags) if (flag.isSelected()) packs += flag.getText();
    try {
      cpu = Program.load(data, (Integer) width.getSelectedItem(), packs, hex(base));
      image = data;
      name = title;
      width.setSelectedItem(cpu.xlen());
      refresh();
    } catch (IllegalArgumentException ex) {
      status.setText("Load failed • " + ex.getMessage());
    }
  }

  void advance(int count) {
    try {
      for (int i = 0; i < count && cpu.stopReason().isEmpty(); i++) cpu.step();
      if (!cpu.stopReason().isEmpty()) timer.stop();
      refresh();
    } catch (IllegalArgumentException ex) {
      timer.stop();
      refresh();
      status.setText("Trap at 0x" + cpu.x(32).toString(16) + " • " + ex.getMessage());
    }
  }

  private void refresh() {
    var current = cpu.x(32);
    String next =
        current.add(BigInteger.valueOf(3)).bitLength() > cpu.xlen()
            ? "—"
            : String.format("%08x", cpu.load(current, 4));
    pc.setText(
        " PC 0x"
            + current.toString(16)
            + "   Next 4B "
            + next
            + "   FCSR "
            + String.format("%02x", cpu.fcsr())
            + "   Steps "
            + cpu.retired());
    status.setText(
        name
            + "    RV"
            + cpu.xlen()
            + "I"
            + cpu.extensions()
            + "    "
            + (timer.isRunning()
                ? "Running"
                : cpu.stopReason().isEmpty() ? "Paused" : cpu.stopReason()));
    for (int i = 0; i < 32; i++) {
      var v = cpu.x(i);
      integers.setValueAt("x" + i + " " + ABI[i], i, 0);
      integers.setValueAt(String.format("%0" + cpu.xlen() / 4 + "x", v), i, 1);
      integers.setValueAt(
          v.testBit(cpu.xlen() - 1) ? v.subtract(BigInteger.ONE.shiftLeft(cpu.xlen())) : v, i, 2);
      long bits = cpu.floating(i);
      floating.setValueAt("f" + i, i, 0);
      floating.setValueAt(String.format("%016x", bits), i, 1);
      floating.setValueAt(
          bits >>> 32 == 0xffffffffL
              ? Float.intBitsToFloat((int) bits)
              : Double.longBitsToDouble(bits),
          i,
          2);
    }
    showMemory();
  }

  private void showMemory() {
    try {
      var a = hex(address);
      if (session != null) {
        session.watch(a);
        if (session.isRunning()) return;
      }
      var out = new StringBuilder("Address      +0 +1 +2 +3  +4 +5 +6 +7\n\n");
      for (int row = 0; row < 20 && a.bitLength() <= cpu.xlen(); row++) {
        out.append(String.format("%08x     ", a));
        for (int i = 0; i < 8 && a.bitLength() <= cpu.xlen(); i++, a = a.add(BigInteger.ONE))
          out.append(String.format(i == 4 ? " %02x " : "%02x ", cpu.load(a, 1)));
        out.append("\n");
      }
      memory.setText(out.toString());
      memory.setCaretPosition(0);
    } catch (IllegalArgumentException ex) {
      memory.setText("Invalid hex address");
    }
  }
}
