package org;

import coreforge.Kernel;
import java.awt.*;
import java.math.BigInteger;
import java.util.LinkedHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

/** Live Doom variable table opened alongside Doom for lag-free editing and freezing. */
final class DoomCheatSheet extends JFrame {
  record Entry(String name, long address, boolean pointerHealth) {
    long resolve(Kernel<?> cpu) {
      if (!pointerHealth) return address;
      long mo = read(cpu, address, 8);
      return mo == 0 ? 0 : mo + 0xa4;
    }
  }

  private record Pending(long address, int value, boolean toggleFreeze) {}

  record State(long[] addrs, int[] values, boolean[] frozen) {}

  static final Entry[] ENTRIES = {
    new Entry("God / Noclip (1/2/3)", 0x01c0d7f0L, false),
    new Entry("Health (HUD)", 0x01c0d74cL, false),
    new Entry("Health (live mo->hp)", 0x01c0d720L, true),
    new Entry("Armor", 0x01c0d750L, false),
    new Entry("Armor type (0–2)", 0x01c0d754L, false),
    new Entry("Fire Rate (tics, 1=max)", 0x01c0d838L, false),
    new Entry("Bullets", 0x01c0d7c8L, false),
    new Entry("Shells", 0x01c0d7ccL, false),
    new Entry("Cells", 0x01c0d7d0L, false),
    new Entry("Rockets", 0x01c0d7d4L, false),
    new Entry("Backpack (0/1)", 0x01c0d788L, false),
    new Entry("Own Shotgun (0/1)", 0x01c0d7acL, false),
    new Entry("Own Chaingun (0/1)", 0x01c0d7b0L, false),
    new Entry("Own Rocket L. (0/1)", 0x01c0d7b4L, false),
    new Entry("Own Plasma (0/1)", 0x01c0d7b8L, false),
    new Entry("Own BFG (0/1)", 0x01c0d7bcL, false),
    new Entry("Own Chainsaw (0/1)", 0x01c0d7c0L, false),
    new Entry("Own SSG (0/1)", 0x01c0d7c4L, false),
    new Entry("Blue Card (0/1)", 0x01c0d770L, false),
    new Entry("Yellow Card (0/1)", 0x01c0d774L, false),
    new Entry("Red Card (0/1)", 0x01c0d778L, false),
    new Entry("Invuln (tics)", 0x01c0d758L, false),
    new Entry("Berserk (0/1)", 0x01c0d75cL, false),
    new Entry("Map (1–32)", 0x01c0681cL, false),
    new Entry("Skill (0–4)", 0x01c06828L, false),
    new Entry("No Monsters (0/1)", 0x01c066b4L, false),
    new Entry("Fast Monsters (0/1)", 0x01c066acL, false),
    new Entry("Level Time (tics)", 0x01c06ba4L, false),
  };

  final DefaultTableModel model =
      new DefaultTableModel(new String[] {"Name", "Address", "Value", "Frozen"}, ENTRIES.length);
  final JTable table = new JTable(model);
  final JTextField valueField = new JTextField(7);
  final JLabel info = new JLabel("Select a row to edit or freeze (4-byte int)");
  private final DoomDemo session;
  private final LinkedHashMap<Long, Integer> frozen = new LinkedHashMap<>();
  private final ConcurrentLinkedQueue<Pending> pending = new ConcurrentLinkedQueue<>();
  private final long[] lastAddrs = new long[ENTRIES.length];
  private final int[] lastValues = new int[ENTRIES.length];
  private final boolean[] lastFrozen = new boolean[ENTRIES.length];
  private boolean initialized;

  static long read(Kernel<?> cpu, long address, int bytes) {
    return cpu.load(BigInteger.valueOf(address), bytes).longValue();
  }

  static void write32(Kernel<?> cpu, long address, int value) {
    cpu.store(BigInteger.valueOf(address), 4, BigInteger.valueOf(value & 0xffffffffL));
  }

  static int parseInt(String text) {
    String s = text.strip();
    if (s.startsWith("0x") || s.startsWith("0X")) return Integer.parseUnsignedInt(s.substring(2), 16);
    if (s.startsWith("-0x") || s.startsWith("-0X")) return -Integer.parseUnsignedInt(s.substring(3), 16);
    return Integer.parseInt(s);
  }

  DoomCheatSheet(DoomDemo session, Consumer<String> onSelectAddress) {
    super("CoreRiscForge • Doom Variables");
    this.session = session;
    setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
    setLayout(new BorderLayout(6, 6));
    table.setDefaultEditor(Object.class, null);
    table.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
    table.setRowHeight(22);
    table.getColumnModel().getColumn(0).setPreferredWidth(185);
    table.getColumnModel().getColumn(1).setPreferredWidth(95);
    table.getColumnModel().getColumn(2).setPreferredWidth(70);
    table.getColumnModel().getColumn(3).setPreferredWidth(55);
    for (int i = 0; i < ENTRIES.length; i++) model.setValueAt(ENTRIES[i].name(), i, 0);
    table.getSelectionModel().addListSelectionListener(e -> {
      int row = table.getSelectedRow();
      if (!e.getValueIsAdjusting() && row >= 0) {
        valueField.setText(String.valueOf(model.getValueAt(row, 2)));
        String hex = String.valueOf(model.getValueAt(row, 1)).replaceFirst("^0x", "");
        if (!"—".equals(hex)) onSelectAddress.accept(hex);
      }
    });
    add(new JScrollPane(table), BorderLayout.CENTER);
    var controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
    controls.add(new JLabel("Val"));
    controls.add(valueField);
    var writeBtn = new JButton("Write");
    writeBtn.addActionListener(e -> submit(false));
    var freezeBtn = new JButton("Freeze");
    freezeBtn.addActionListener(e -> submit(true));
    controls.add(writeBtn);
    controls.add(freezeBtn);
    var bottom = new JPanel(new GridLayout(2, 1));
    bottom.add(controls);
    bottom.add(info);
    add(bottom, BorderLayout.SOUTH);
    setSize(440, 560);
  }

  /** Called on the worker thread each tick; drains queued edits and reapplies frozen entries. */
  void tick(Kernel<?> cpu) {
    Pending p;
    while ((p = pending.poll()) != null) {
      write32(cpu, p.address(), p.value());
      if (p.toggleFreeze()) {
        if (frozen.remove(p.address()) == null) frozen.put(p.address(), p.value());
      }
    }
    for (var entry : frozen.entrySet()) write32(cpu, entry.getKey(), entry.getValue());
  }

  /** Called on the worker thread during snapshot capture (lock already held). */
  State capture(Kernel<?> cpu) {
    long[] addrs = new long[ENTRIES.length];
    int[] values = new int[ENTRIES.length];
    boolean[] flags = new boolean[ENTRIES.length];
    for (int i = 0; i < ENTRIES.length; i++) {
      long addr = ENTRIES[i].resolve(cpu);
      addrs[i] = addr;
      values[i] = addr == 0 ? 0 : (int) read(cpu, addr, 4);
      flags[i] = addr != 0 && frozen.containsKey(addr);
    }
    return new State(addrs, values, flags);
  }

  /** Called on the Swing EDT; updates only changed cells without touching runLock. */
  void applyState(State state) {
    for (int i = 0; i < ENTRIES.length; i++) {
      long addr = state.addrs()[i];
      int val = state.values()[i];
      boolean frz = state.frozen()[i];
      if (!initialized || lastAddrs[i] != addr) {
        lastAddrs[i] = addr;
        model.setValueAt(addr == 0 ? "—" : String.format("0x%08x", addr), i, 1);
      }
      if (!initialized || lastValues[i] != val) {
        lastValues[i] = val;
        model.setValueAt(val, i, 2);
      }
      if (!initialized || lastFrozen[i] != frz) {
        lastFrozen[i] = frz;
        model.setValueAt(frz ? "YES" : "", i, 3);
      }
    }
    initialized = true;
  }

  private void submit(boolean toggleFreeze) {
    int row = table.getSelectedRow();
    if (row < 0) {
      info.setText("Select a row first");
      return;
    }
    long addr = lastAddrs[row];
    if (addr == 0) {
      info.setText("Address unavailable until level loads");
      return;
    }
    try {
      int val = parseInt(valueField.getText());
      pending.add(new Pending(addr, val, toggleFreeze));
      if (!session.isRunning()) {
        session.withCpu(k -> {
          tick(k);
          applyState(capture(k));
        });
      }
      info.setText(ENTRIES[row].name() + " = " + val);
    } catch (IllegalArgumentException ex) {
      info.setText("Invalid value");
    }
  }
}
