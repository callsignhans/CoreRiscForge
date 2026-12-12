package coreforge;

import org.junit.jupiter.api.Test;

import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.writeProgram;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RejectsUnalignedInstructionFetchBeforeExecutingTest {
    @Test
    void rejectsUnalignedInstructionFetchBeforeExecuting() {
        Kernel32 cpu = new Kernel32();
        cpu.writeReg(6, new Register32(17));
        cpu.writeReg(7, new Register32(25));
        cpu.writeReg(PC, new Register32(2));
        writeProgram(cpu, 2, 0x007302B3); // add x5, x6, x7

        assertThrows(IllegalArgumentException.class, cpu::step);

        assertEquals(0, cpu.readReg(5).value);
        assertEquals(2, cpu.readReg(PC).value);
    }
}
