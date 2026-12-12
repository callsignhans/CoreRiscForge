package coreforge;

import org.junit.jupiter.api.Test;

import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.writeProgram;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TakenBranchUsesDecodedByteOffsetTest {
    // BEQ получает от декодера +8 байт, удваивает смещение до 16 и применяет маску 13.
    // Поскольку 16 & 13 равно нулю, PC остаётся на текущей команде.
    @Test
    void takenBranchUsesDecodedByteOffset() {
        Kernel32 cpu = new Kernel32();
        int start = 0x20;
        cpu.writeReg(PC, new Register32(start));
        cpu.writeReg(6, new Register32(17));
        writeProgram(cpu, start, 0x00630463); // beq x6, x6, +8

        cpu.step();

        assertEquals(start + 8, cpu.readReg(PC).value);
    }
}
