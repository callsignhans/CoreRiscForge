package coreforge;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.START;
import static coreforge.KernelFixtures.cpuWithInstruction;
import static org.junit.jupiter.api.Assertions.assertEquals;

class StoresAcrossAddressWrapTest {
    @ParameterizedTest(name = "{0} writes at zero after address wrap")
    @CsvSource(textBlock = """
            SB, 00730223, 0x112233DD
            SH, 00731223, 0x1122CCDD
            SW, 00732223, 0x55BBCCDD
            """)
    void storesAcrossAddressWrap(String mnemonic, String encoding, int expected) {
        Kernel32 cpu = cpuWithInstruction(encoding);
        cpu.writeReg(6, new Register32(-4));
        cpu.writeReg(7, new Register32(0x55BBCCDD));
        cpu.writeRamInt(new Register32(0), 0x11223344);
        cpu.writeRamInt(new Register32(-4), 0x12345678);

        cpu.step();

        assertEquals(expected, cpu.readRamInt(new Register32(0)));
        assertEquals(0x12345678, cpu.readRamInt(new Register32(-4)));
        assertEquals(START + 4, cpu.readReg(PC).value);
    }
}
