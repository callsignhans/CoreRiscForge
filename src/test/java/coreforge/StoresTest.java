package coreforge;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static coreforge.KernelFixtures.DATA;
import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.START;
import static coreforge.KernelFixtures.cpuWithInstruction;
import static org.junit.jupiter.api.Assertions.assertEquals;

class StoresTest {
    @ParameterizedTest(name = "{0} writes only its width at x6 - 4")
    @CsvSource(textBlock = """
            SB, FE730E23, 0x112233DD
            SH, FE731E23, 0x1122CCDD
            SW, FE732E23, 0x55BBCCDD
            """)
    void stores(String mnemonic, String encoding, int expected) {
        Kernel32 cpu = cpuWithInstruction(encoding);
        cpu.writeReg(6, new Register32(DATA + 4));
        cpu.writeReg(7, new Register32(0x55BBCCDD));
        cpu.writeRamInt(new Register32(DATA), 0x11223344);

        cpu.step();

        assertEquals(expected, cpu.readRamInt(new Register32(DATA)));
        assertEquals(START + 4, cpu.readReg(PC).value);
    }
}
