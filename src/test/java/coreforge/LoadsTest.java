package coreforge;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static coreforge.KernelFixtures.DATA;
import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.START;
import static coreforge.KernelFixtures.cpuWithInstruction;
import static org.junit.jupiter.api.Assertions.assertEquals;

class LoadsTest {
    // При расширении знака смещения Register32 вычисляет 0xFFC & 12 и получает +12 вместо −4.
    // Все пять команд читают ноль из незаписанной памяти на 16 байт выше нужного адреса.
    @ParameterizedTest(name = "{0} reads from x6 - 4")
    @CsvSource(textBlock = """
            LB,  FFC30283, -127
            LBU, FFC34283, 129
            LH,  FFC31283, -32639
            LHU, FFC35283, 32897
            LW,  FFC32283, 0x12348081
            """)
    void loads(String mnemonic, String encoding, int expected) {
        Kernel32 cpu = cpuWithInstruction(encoding);
        cpu.writeReg(6, new Register32(DATA + 4));
        cpu.writeRamInt(new Register32(DATA), 0x12348081);

        cpu.step();

        assertEquals(expected, cpu.readReg(5).value);
        assertEquals(START + 4, cpu.readReg(PC).value);
    }
}
