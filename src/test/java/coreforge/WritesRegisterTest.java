package coreforge;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.START;
import static coreforge.KernelFixtures.cpuWithInstruction;
import static org.junit.jupiter.api.Assertions.assertEquals;

class WritesRegisterTest {
    // Register operations use x5, x6, x7. Immediate operations use x5, x6, imm.
    // В ADDI и LUI метод createFromSignImmutable применяет ширину поля (12 или 32) как маску
    // и теряет биты операнда. SLTU и SLTIU сравнивают знаки в знаковом порядке, поэтому
    // считают значения с установленным старшим битом меньшими при беззнаковом сравнении.
    @ParameterizedTest(name = "{0} with x6={2}, x7={3} produces {4}")
    @CsvSource(textBlock = """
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
