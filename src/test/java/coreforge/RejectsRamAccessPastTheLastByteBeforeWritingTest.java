package coreforge;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RejectsRamAccessPastTheLastByteBeforeWritingTest {
    @Test
    void rejectsRamAccessPastTheLastByteBeforeWriting() {
        Kernel32 cpu = new Kernel32();
        var lastAddress = new Register32(0xFFFFFFFF);
        cpu.writeRamByte(new Register32(0), (byte) 0xBB);
        cpu.writeRamByte(lastAddress, (byte) 0xAA);

        assertThrows(IllegalArgumentException.class, () -> cpu.readRamShort(lastAddress));
        assertThrows(IllegalArgumentException.class, () -> cpu.writeRamShort(lastAddress, (short) 0x1234));

        assertEquals(0xAA, Byte.toUnsignedInt(cpu.readRamByte(lastAddress)));
        assertEquals(0xBB, Byte.toUnsignedInt(cpu.readRamByte(new Register32(0))));
    }
}
