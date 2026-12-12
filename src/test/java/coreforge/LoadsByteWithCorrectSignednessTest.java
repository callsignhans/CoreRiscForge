package coreforge;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.writeProgram;
import static org.junit.jupiter.api.Assertions.assertEquals;

class LoadsByteWithCorrectSignednessTest {
    // Обе команды используют число 12 как маску для смещения: 0xFFF превращается в +12 вместо −1.
    // Поэтому они читают ноль из 0x10D ещё до проверки знака байта 0x80 по адресу 0x100.
    @ParameterizedTest(name = "{0} loads the byte with the correct extension")
    @CsvSource({"LB, FFF30283, -128", "LBU, FFF34283, 128"})
    void loadsByteWithCorrectSignedness(String mnemonic, String instruction, int expected) {
        Kernel32 cpu = new Kernel32();
        cpu.writeReg(6, new Register32(0x101));
        cpu.writeRamByte(new Register32(0x100), (byte) 0x80);
        writeProgram(cpu, 0, Integer.parseUnsignedInt(instruction, 16));

        cpu.step();

        assertEquals(expected, cpu.readReg(5).value, mnemonic);
        assertEquals(4, cpu.readReg(PC).value);
    }
}
