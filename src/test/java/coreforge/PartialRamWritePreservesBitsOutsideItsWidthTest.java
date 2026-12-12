package coreforge;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PartialRamWritePreservesBitsOutsideItsWidthTest {
    @Test
    void partialRamWritePreservesBitsOutsideItsWidth() {
        Kernel32 cpu = new Kernel32();
        var address = new Register32(0x100);
        cpu.writeRamShort(address, (short) 0xABCD);

        cpu.writeRamBits(address, new Register32(0x012), (byte) 9);

        assertEquals(0xAA12, Short.toUnsignedInt(cpu.readRamShort(address)));
        assertEquals(0x012, cpu.readRamBits(address, (byte) 9).value);
    }
}
