package coreforge;

import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.START;
import static coreforge.KernelFixtures.cpuWithInstruction;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class WritesRegisterTest {
  @ParameterizedTest(name = "{0} with x6={2}, x7={3} produces {4}")
  @CsvSource(
      textBlock =
          """
          ADD,   007302B3, 2147483647, 1, -2147483648
          ADD,   007302B3, -2147483648, -1, 2147483647
          ADD,   007302B3, -1, 1, 0
          ADDI,  00130293, 2147483647, 0, -2147483648
          ADDI,  FFF30293, -2147483648, 0, 2147483647
          ADDI,  80030293, 0, 0, -2048
          ADDI,  7FF30293, 0, 0, 2047
          LUI,   800002B7, 0, 0, -2147483648
          SLTU,  007332B3, 0, -2147483648, 1
          SLTU,  007332B3, -1, 1, 0
          SLTU,  007332B3, 1, -1, 1
          ADDI,  FFD30293, 1, 0, -2
          SLTIU, 00433293, -1, 0, 0
          LUI,   FFFFF2B7, 0, 0, -4096
          AUIPC, FFFFF297, 0, 0, -4032
          SUB,   407302B3, 10, 25, -15
          SLL,   007312B3, 3, 33, 6
          SLT,   007322B3, -1, 1, 1
          SLT,   007322B3, 1, -1, 0
          XOR,   007342B3, 0x0F0F, 0x00FF, 0x0FF0
          SRL,   007352B3, -2147483648, 31, 1
          SRA,   407352B3, -2147483648, 31, -1
          OR,    007362B3, 0x0F00, 0x00F0, 0x0FF0
          AND,   007372B3, 0x0FF0, 0x00FF, 0x00F0
          SLLI,  00431293, 3, 0, 48
          SLLI,  01F31293, 1, 0, -2147483648
          SLTI,  FFC32293, -5, 0, 1
          SLTI,  FFC32293, -4, 0, 0
          XORI,  FFF34293, 0x0F0F, 0, -3856
          ORI,   FFC36293, 0x0001, 0, -3
          ANDI,  FFF37293, -42, 0, -42
          ANDI,  0FF37293, 0x1234, 0, 0x0034
          """)
  void writesRegister(String mnemonic, String encoding, int left, int right, int expected) {
    Kernel32 cpu = cpuWithInstruction(encoding);
    cpu.writeReg(5, new Register32(0x5555));
    cpu.writeReg(6, new Register32(left));
    cpu.writeReg(7, new Register32(right));

    cpu.step();

    assertEquals(expected, cpu.readReg(5).value);
    assertEquals(START + 4, cpu.readReg(PC).value);
  }
}
