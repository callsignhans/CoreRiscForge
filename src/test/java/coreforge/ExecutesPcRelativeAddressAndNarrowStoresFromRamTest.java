package coreforge;

import org.junit.jupiter.api.Test;

import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.writeProgram;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ExecutesPcRelativeAddressAndNarrowStoresFromRamTest {
    @Test
    void executesPcRelativeAddressAndNarrowStoresFromRam() {
        Kernel32 cpu = new Kernel32();
        cpu.writeReg(PC, new Register32(0x20));
        cpu.writeReg(6, new Register32(0x80FFABCD));
        Register32 dataAddress = new Register32(0x101C);
        cpu.writeRamInt(dataAddress, 0x11223344);
        writeProgram(cpu, 0x20,
                0x00001497, // auipc x9, 0x1
                0xFE648EA3, // sb x6, -3(x9)
                0xFE649F23  // sh x6, -2(x9)
        );

        cpu.step();
        assertEquals(0x1020, cpu.readReg(9).value);
        assertEquals(0x24, cpu.readReg(PC).value);

        cpu.step();
        assertEquals(0x1122CD44, cpu.readRamInt(dataAddress));
        assertEquals(0x28, cpu.readReg(PC).value);

        cpu.step();
        assertEquals(0xABCDCD44, cpu.readRamInt(dataAddress));
        assertEquals(0x2C, cpu.readReg(PC).value);
    }
}
