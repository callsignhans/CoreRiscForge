package coreforge;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReadsAndWritesLittleEndianRamAcrossTheSignedAddressBoundaryTest {
    @Test
    void readsAndWritesLittleEndianRamAcrossTheSignedAddressBoundary() {
        Kernel32 cpu = new Kernel32();
        var address = new Register32(0x7FFFFFFC);

        assertEquals(0L, cpu.readRamLong(address));
        cpu.writeRamLong(address, 0xFEDCBA9876543210L);

        assertEquals(0x10, Byte.toUnsignedInt(cpu.readRamByte(address)));
        assertEquals(0x76543210, cpu.readRamInt(address));
        assertEquals(0xFEDCBA98, cpu.readRamInt(new Register32(0x80000000)));
        assertEquals(0xFEDCBA9876543210L, cpu.readRamLong(address));
    }
}
