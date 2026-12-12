package coreforge;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.START;
import static coreforge.KernelFixtures.cpuWithInstruction;
import static org.junit.jupiter.api.Assertions.assertEquals;

class IndirectJumpCanReuseSourceAsLinkTest {
    // JALR успевает прочитать исходный x6, но сбрасывает младший бит смещения до сложения.
    // При смещениях 0 и 1 нечётная база остаётся нечётной; при базе 0xFF теряется перенос в 0x100.
    @ParameterizedTest(name = "JALR x6 uses original x6={0} with encoded instruction {1}")
    @CsvSource(textBlock = """
            257, 00030367, 256
            255, 00130367, 256
             -1, 00130367, 0
            """)
    void indirectJumpCanReuseSourceAsLink(int base, String encoding, int expectedTarget) {
        Kernel32 cpu = cpuWithInstruction(encoding);
        cpu.writeReg(6, new Register32(base));

        cpu.step();

        assertEquals(START + 4, cpu.readReg(6).value);
        assertEquals(expectedTarget, cpu.readReg(PC).value);
    }
}
