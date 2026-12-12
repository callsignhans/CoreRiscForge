package coreforge;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.START;
import static coreforge.KernelFixtures.cpuWithInstruction;
import static org.junit.jupiter.api.Assertions.assertEquals;

class JumpsTest {
    // JAL удваивает смещение −4, затем маска 21 превращает −8 в +16.
    // У JALR маска 12 превращает −4 в +12, а младший бит итогового адреса остаётся установленным.
    @ParameterizedTest(name = "{0} sets the target and saves the return address")
    @CsvSource(textBlock = """
            JAL,  FFDFF2EF, 0x3C
            JALR, FFC302E7, 0x100
            """)
    void jumps(String mnemonic, String encoding, int target) {
        Kernel32 cpu = cpuWithInstruction(encoding);
        // JALR must clear bit zero of the sum: (0x105 - 4) & ~1.
        cpu.writeReg(6, new Register32(0x105));

        cpu.step();

        assertEquals(START + 4, cpu.readReg(5).value);
        assertEquals(target, cpu.readReg(PC).value);
    }
}
