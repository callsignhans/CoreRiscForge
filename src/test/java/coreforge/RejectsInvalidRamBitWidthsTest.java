package coreforge;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertThrows;

class RejectsInvalidRamBitWidthsTest {
    @ParameterizedTest
    @ValueSource(bytes = {0, 33})
    void rejectsInvalidRamBitWidths(byte width) {
        Kernel32 cpu = new Kernel32();
        var address = new Register32(0x100);

        assertThrows(IllegalArgumentException.class, () -> cpu.readRamBits(address, width));
        assertThrows(IllegalArgumentException.class,
                () -> cpu.writeRamBits(address, new Register32(1), width));
    }
}
