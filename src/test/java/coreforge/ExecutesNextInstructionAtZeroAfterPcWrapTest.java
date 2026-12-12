package coreforge;

import org.junit.jupiter.api.Test;

import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.cpuWithInstructionAt;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ExecutesNextInstructionAtZeroAfterPcWrapTest {
    @Test
    void executesNextInstructionAtZeroAfterPcWrap() {
        Kernel32 cpu = cpuWithInstructionAt(-4, "00001297"); // auipc x5, 1
        cpu.writeRamInt(new Register32(0), 0x00528333); // add x6, x5, x5

        cpu.step();
        assertEquals(4092, cpu.readReg(5).value);
        assertEquals(0, cpu.readReg(PC).value);

        cpu.step();
        assertEquals(8184, cpu.readReg(6).value);
        assertEquals(4, cpu.readReg(PC).value);
    }
}
