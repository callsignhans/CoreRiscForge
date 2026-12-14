package coreforge;

import static coreforge.Rv64Fixtures.DATA;
import static coreforge.Rv64Fixtures.PC;
import static coreforge.Rv64Fixtures.START;
import static coreforge.Rv64Fixtures.cpuWithInstruction;
import static org.junit.jupiter.api.Assertions.assertEquals;

import coreforge.Rv64Fixtures.FakeKernel64;
import coreforge.Rv64Fixtures.FakeRegister64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class Rv64ExecutionTest {
  @ParameterizedTest(name = "{0} x5, x6, x7 produces {4}")
  @CsvSource(
      textBlock =
          """
          ADDIW,  0013029B, 0x000000017FFFFFFF, 0x0000000000000000, 0xFFFFFFFF80000000
          ADDIW,  FFD3029B, 0x0000000000000001, 0x0000000000000000, 0xFFFFFFFFFFFFFFFE
          ADDIW,  0013029B, 0xDEADBEEF00000005, 0x0000000000000000, 0x0000000000000006
          ADDW,   007302BB, 0x123456787FFFFFFF, 0x0000000200000001, 0xFFFFFFFF80000000
          ADDW,   007302BB, 0xFFFFFFFFFFFFFFFF, 0x0000000000000002, 0x0000000000000001
          SUBW,   407302BB, 0xAAAABBBB00000001, 0x1111222200000002, 0xFFFFFFFFFFFFFFFF
          SUBW,   407302BB, 0x0000000080000000, 0x0000000000000001, 0x000000007FFFFFFF
          SLLW,   007312BB, 0x0000000000000001, 0x000000000000003F, 0xFFFFFFFF80000000
          SLLW,   007312BB, 0xFFFFFFFF00000003, 0x0000000000000002, 0x000000000000000C
          SRLW,   007352BB, 0xFFFFFFFF80000000, 0x0000000000000000, 0xFFFFFFFF80000000
          SRLW,   007352BB, 0xFFFFFFFF80000000, 0x0000000000000001, 0x0000000040000000
          SRLW,   007352BB, 0xFFFFFFFF80000000, 0x000000000000003F, 0x0000000000000001
          SRAW,   407352BB, 0x0000000080000000, 0x0000000000000001, 0xFFFFFFFFC0000000
          SRAW,   407352BB, 0x0000000080000000, 0x000000000000003F, 0xFFFFFFFFFFFFFFFF
          SRAW,   407352BB, 0xFFFFFFFF40000000, 0x0000000000000001, 0x0000000020000000
          SLLI,   02431293, 0x0000000000000005, 0x0000000000000000, 0x0000005000000000
          SLLI,   03F31293, 0x0000000000000001, 0x0000000000000000, 0x8000000000000000
          SRLI,   02435293, 0x8000000000000000, 0x0000000000000000, 0x0000000008000000
          SRLI,   03F35293, 0x8000000000000000, 0x0000000000000000, 0x0000000000000001
          SRAI,   42435293, 0x8000000000000000, 0x0000000000000000, 0xFFFFFFFFF8000000
          SRAI,   43F35293, 0x8000000000000000, 0x0000000000000000, 0xFFFFFFFFFFFFFFFF
          SLLIW,  01F3129B, 0x0000000000000001, 0x0000000000000000, 0xFFFFFFFF80000000
          SLLIW,  0043129B, 0xFFFFFFFF0F000003, 0x0000000000000000, 0xFFFFFFFFF0000030
          SRLIW,  01F3529B, 0xFFFFFFFF80000000, 0x0000000000000000, 0x0000000000000001
          SRLIW,  0013529B, 0xFFFFFFFF80000000, 0x0000000000000000, 0x0000000040000000
          SRAIW,  41F3529B, 0x0000000080000000, 0x0000000000000000, 0xFFFFFFFFFFFFFFFF
          SRAIW,  4013529B, 0xFFFFFFFF40000000, 0x0000000000000000, 0x0000000020000000
          """)
  void executesArithmeticAndShiftInstructions(
      String mnemonic, String encoding, String leftHex, String rightHex, String expectedHex) {
    FakeKernel64 cpu = cpuWithInstruction(encoding);
    cpu.writeReg(5, new FakeRegister64(0x5555L));
    cpu.writeReg(6, new FakeRegister64(Long.parseUnsignedLong(leftHex.substring(2), 16)));
    cpu.writeReg(7, new FakeRegister64(Long.parseUnsignedLong(rightHex.substring(2), 16)));

    cpu.step();

    long expected = Long.parseUnsignedLong(expectedHex.substring(2), 16);
    assertEquals(expected, cpu.readReg(5).value);
    assertEquals(START + 4, cpu.readReg(PC).value);
  }

  @Test
  void loadsDoublewordWithSignedOffset() {
    FakeKernel64 cpu = cpuWithInstruction("FF833283"); // ld x5, -8(x6)
    long expected = 0x1122_3344_5566_7788L;
    cpu.writeReg(6, new FakeRegister64(DATA + 8));
    cpu.writeRamLong(new FakeRegister64(DATA), expected);

    cpu.step();

    assertEquals(expected, cpu.readReg(5).value);
    assertEquals(START + 4, cpu.readReg(PC).value);
  }

  @Test
  void loadsWordUnsignedWithZeroExtension() {
    FakeKernel64 cpu = cpuWithInstruction("FFC36283"); // lwu x5, -4(x6)
    cpu.writeReg(6, new FakeRegister64(DATA + 4));
    cpu.writeRamInt(new FakeRegister64(DATA), 0x8000_0081);

    cpu.step();

    assertEquals(0x0000_0000_8000_0081L, cpu.readReg(5).value);
    assertEquals(START + 4, cpu.readReg(PC).value);
  }

  @Test
  void storesDoublewordWithSignedOffset() {
    FakeKernel64 cpu = cpuWithInstruction("FE733C23"); // sd x7, -8(x6)
    long stored = 0x0123_4567_89AB_CDEFL;
    cpu.writeReg(6, new FakeRegister64(DATA + 8));
    cpu.writeReg(7, new FakeRegister64(stored));
    cpu.writeRamLong(new FakeRegister64(DATA), -1L);

    cpu.step();

    assertEquals(stored, cpu.readRamLong(new FakeRegister64(DATA)));
    assertEquals(START + 4, cpu.readReg(PC).value);
  }
}
