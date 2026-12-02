package coreforge;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class Kernel32ProgramTest {
    @Test
    void executesAddStoreAddFromRam() {
        Kernel32 cpu = new Kernel32();
        cpu.writeReg(6, new Register32(17));
        cpu.writeReg(7, new Register32(25));
        cpu.writeReg(9, new Register32(0x100));

        int[] program = {
                0x007302B3, // add x5, x6, x7
                0x0054A223, // sw x5, 4(x9)
                0x00728433  // add x8, x5, x7
        };
        for (int i = 0; i < program.length; i++) {
            cpu.writeRamInt(new Register32(i * Integer.BYTES), program[i]);
        }

        for (int i = 0; i < program.length; i++) {
            cpu.step();
        }

        assertEquals(42, cpu.readReg(5).value);
        assertEquals(42, cpu.readRamInt(new Register32(0x104)));
        assertEquals(67, cpu.readReg(8).value);
        assertEquals(12, cpu.readReg(KernelCommand.REGISTER_COUNT - 1).value);
    }
}
