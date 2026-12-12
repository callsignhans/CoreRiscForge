package coreforge;

import org.junit.jupiter.api.Test;

import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.writeProgram;
import static org.junit.jupiter.api.Assertions.assertEquals;

class DiscardsInstructionWritesToZeroRegisterTest {
    @Test
    void discardsInstructionWritesToZeroRegister() {
        Kernel32 cpu = new Kernel32();
        cpu.writeReg(6, new Register32(17));
        cpu.writeReg(7, new Register32(25));
        writeProgram(cpu, 0,
                0x00730033, // add x0, x6, x7
                0x00600433  // add x8, x0, x6
        );

        cpu.step();
        cpu.step();

        assertEquals(0, cpu.readReg(0).value);
        assertEquals(17, cpu.readReg(8).value);
        assertEquals(8, cpu.readReg(PC).value);
    }
}
