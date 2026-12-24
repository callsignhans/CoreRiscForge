package coreforge;

import static coreforge.KernelFixtures.DATA;
import static coreforge.KernelFixtures.PC;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import coreforge.KernelDebug.DumpWidth;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConsoleTest {
  @Test
  void runsDebuggerCommandsUntilQuit() throws IOException {
    Kernel32 cpu = new Kernel32();
    cpu.writeReg(5, new Register32(0x2A));
    cpu.writeReg(PC, new Register32(0x40));
    cpu.writeRamLong(new Register32(DATA), 0x0102_0304_0506_0789L);

    String script =
        String.join(
            System.lineSeparator(),
            "",
            "help",
            "state",
            "dump ram 0x100 1 byte",
            "dump ram 256 1 short",
            "dump ram 0X100 1 int",
            "dump ram 0x100 1 long",
            "dump rom 0x100 1 byte",
            "dump ram 0x100 1 word",
            "dump ram 0xFFFFFFFF 2 byte",
            "help extra",
            "bogus",
            "quit",
            "help");
    StringWriter output = new StringWriter();
    Console console = new Console(cpu, new StringReader(script), output);

    console.run();

    List<String> lines = output.toString().lines().toList();
    assertTrue(
        lines.contains(
            "state | regs | dump ram <address> <count> <byte|short|int|long> | help | quit"));
    assertTrue(lines.contains("x5 = 0x2a"));
    assertTrue(lines.contains("pc = 0x40"));
    assertTrue(lines.contains("0x00000100 = 0x89"));
    assertTrue(lines.contains("0x00000100 = 0x0789"));
    assertTrue(lines.contains("0x00000100 = 0x05060789"));
    assertTrue(lines.contains("0x00000100 = 0x0102030405060789"));
    assertTrue(lines.contains("Error: Usage: dump ram <address> <count> <byte|short|int|long>"));
    assertTrue(lines.contains("Error: Expected width: byte, short, int or long"));
    assertTrue(lines.contains("Error: Dump exceeds the RV32 address range"));
    assertTrue(lines.contains("Error: Usage: help"));
    assertTrue(lines.contains("Unknown command. Type help."));
    assertEquals(
        1,
        lines.stream()
            .filter(
                line ->
                    line.equals(
                        "state | regs | dump ram <address> <count> <byte|short|int|long> | help |"
                            + " quit"))
            .count());
  }

  @Test
  void executesRegsAndStopsOnEof() throws IOException {
    Kernel32 cpu = new Kernel32();
    StringWriter output = new StringWriter();
    Console console = new Console(cpu, new StringReader("regs"), output);

    console.run();

    List<String> lines = output.toString().lines().toList();
    assertEquals(KernelCommand.REGISTER_COUNT, lines.size());
    assertEquals("x0 = 0x0", lines.get(0));
    assertEquals("pc = 0x0", lines.get(lines.size() - 1));
    assertFalse(console.execute("quit"));
  }

  @Test
  void rejectsNegativeMemoryDumpArguments() {
    Kernel32 cpu = new Kernel32();

    assertThrows(IllegalArgumentException.class, () -> cpu.dumpMemory(-1, 1, DumpWidth.BYTE));
    assertThrows(IllegalArgumentException.class, () -> cpu.dumpMemory(0, -1, DumpWidth.BYTE));
  }

  @Test
  void supportsKernelDebugAndConsoleEquallyAcrossAllKernels() throws IOException {
    for (int xlen : new int[] {32, 64, 128}) {
      Kernel<?> cpu = Kernel.create(xlen, "MAFDBC");
      assertEquals(32, cpu.getNumberPC());
      cpu.set(5, java.math.BigInteger.valueOf(0x1234_5678L));
      cpu.set(32, java.math.BigInteger.valueOf(0x40));
      cpu.store(
          java.math.BigInteger.valueOf(0x100),
          8,
          java.math.BigInteger.valueOf(0x0102_0304_0506_0789L));

      var regs = cpu.dumpRegisters();
      assertEquals(KernelCommand.REGISTER_COUNT, regs.size());
      assertEquals(0x1234_5678L, regs.get(5).value());
      assertEquals(0x40L, regs.get(32).value());
      assertEquals(
          0x0102_0304_0506_0789L,
          cpu.dumpMemory(0x100, 1, DumpWidth.LONG).findFirst().orElseThrow().value());

      var output = new StringWriter();
      new Console(cpu, new StringReader("state\ndump ram 0x100 1 int\nquit\n"), output).run();
      var lines = output.toString().lines().toList();
      assertTrue(lines.contains("x5 = 0x12345678"));
      assertTrue(lines.contains("0x00000100 = 0x05060789"));
    }

    Kernel64 k64 = new Kernel64();
    long topByte = -1L; // 0xFFFF_FFFF_FFFF_FFFF unsigned
    k64.store(
        java.math.BigInteger.ONE.shiftLeft(64).subtract(java.math.BigInteger.ONE),
        1,
        java.math.BigInteger.valueOf(0xAB));
    assertEquals(0xABL, k64.dumpMemory(topByte, 1, DumpWidth.BYTE).findFirst().orElseThrow().value());
    assertThrows(IllegalArgumentException.class, () -> k64.dumpMemory(topByte, 2, DumpWidth.BYTE));

    Kernel128 k128 = new Kernel128();
    assertEquals(1, k128.dumpMemory(topByte, 1, DumpWidth.BYTE).count());
  }
}
