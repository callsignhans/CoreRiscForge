package coreforge;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static coreforge.KernelFixtures.DATA;
import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.START;
import static coreforge.KernelFixtures.cpuWithInstruction;
import static org.junit.jupiter.api.Assertions.assertEquals;

class FenceHasNoDataSideEffectsTest {
    @ParameterizedTest(name = "{0} preserves register and RAM values")
    @CsvSource({"FENCE,0330000F", "FENCE.TSO,8330000F", "PAUSE,0100000F"})
    void fenceHasNoDataSideEffects(String mnemonic, String encoding) {
        Kernel32 cpu = cpuWithInstruction(encoding);
        cpu.writeReg(5, new Register32(7));
        cpu.writeRamInt(new Register32(DATA), 11);

        cpu.step();

        assertEquals(7, cpu.readReg(5).value);
        assertEquals(11, cpu.readRamInt(new Register32(DATA)));
        assertEquals(START + 4, cpu.readReg(PC).value);
    }
}
