package coreforge;

import static coreforge.KernelFixtures.DATA;
import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.START;
import static coreforge.KernelFixtures.cpuWithInstruction;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SystemSpecialFieldsTest {
  @ParameterizedTest(name = "{0} executes with valid zero special fields")
  @CsvSource({"ECALL, 00000073", "EBREAK, 00100073"})
  void acceptsValidSystemEncoding(String mnemonic, String encoding) {
    Kernel32 cpu = cpuWithInstruction(encoding);
    cpu.writeReg(5, new Register32(7));
    cpu.writeRamInt(new Register32(DATA), 11);

    cpu.step();

    assertEquals(7, cpu.readReg(5).value);
    assertEquals(11, cpu.readRamInt(new Register32(DATA)));
    assertEquals(START + 4, cpu.readReg(PC).value);
  }

  // EcallCommand сейчас оставляет startPrecondition() и startAction() пустыми,
  // поэтому некорректные значения в полях imm12, rs1 и rd не приводят к ошибке.
  @ParameterizedTest(name = "rejects {0} ({1})")
  @CsvSource(
      textBlock =
          """
          unsupported imm12 0x002,   00200073
          MRET imm12 0x302,          30200073
          WFI imm12 0x105,           10500073
          ECALL with non-zero rs1,   00008073
          ECALL with non-zero rd,    000000F3
          EBREAK with non-zero rs1,  00108073
          EBREAK with non-zero rd,   001000F3
          """)
  void rejectsInvalidSystemSpecialFields(String reason, String encoding) {
    Kernel32 cpu = cpuWithInstruction(encoding);

    assertThrows(IllegalArgumentException.class, cpu::step);
  }
}
