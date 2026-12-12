package coreforge;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.START;
import static coreforge.KernelFixtures.cpuWithInstruction;
import static org.junit.jupiter.api.Assertions.assertEquals;

class BranchesTest {
    // Each instruction branches backward four bytes when its condition holds.
    // BGE и BGEU проверяют строгое неравенство, поэтому пропускают переход при равных операндах.
    // BLTU и BGEU сравнивают знаки как при знаковом сравнении и путают порядок 1 и 0xFFFFFFFF.
    // При ошибочно взятом переходе удвоение смещения и маска 13 превращают −4 в +8.
    @ParameterizedTest(name = "{0} with x6={2}, x7={3} changes PC by {4}")
    @CsvSource(textBlock = """
            BGE,  FE735EE3,  8,  8, -4
            BLTU, FE736EE3,  1, -1, -4
            BLTU, FE736EE3, -1,  1,  4
            BGEU, FE737EE3,  8,  8, -4
            BGEU, FE737EE3, -1,  1, -4
            BGEU, FE737EE3,  1, -1,  4
            """)
    void branches(String mnemonic, String encoding, int left, int right, int expectedOffset) {
        Kernel32 cpu = cpuWithInstruction(encoding);
        cpu.writeReg(6, new Register32(left));
        cpu.writeReg(7, new Register32(right));

        cpu.step();

        assertEquals(START + expectedOffset, cpu.readReg(PC).value);
    }
}
