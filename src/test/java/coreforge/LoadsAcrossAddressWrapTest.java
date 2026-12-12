package coreforge;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.START;
import static coreforge.KernelFixtures.cpuWithInstruction;
import static org.junit.jupiter.api.Assertions.assertEquals;

class LoadsAcrossAddressWrapTest {
    // Each load or store uses x6 = 0xFFFFFFFC and a positive offset of four.
    // Адрес правильно переходит через ноль. При загрузке LB, LH и LW метод createFromSignImmutable
    // применяет ширину данных (8, 16 или 32) как маску и обнуляет значения из этих примеров.
    @ParameterizedTest(name = "{0} wraps the effective address to zero")
    @CsvSource(textBlock = """
            LB,  00430283, -128
            LBU, 00434283, 128
            LH,  00431283, -32640
            LHU, 00435283, 32896
            LW,  00432283, -2147450752
            """)
    void loadsAcrossAddressWrap(String mnemonic, String encoding, int expected) {
        Kernel32 cpu = cpuWithInstruction(encoding);
        cpu.writeReg(6, new Register32(-4));
        cpu.writeRamInt(new Register32(0), 0x80008080);

        cpu.step();

        assertEquals(expected, cpu.readReg(5).value);
        assertEquals(START + 4, cpu.readReg(PC).value);
    }
}
