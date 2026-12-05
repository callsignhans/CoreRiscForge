package coreforge;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class Kernel32ProgramTest {
    private static final int PC = KernelCommand.REGISTER_COUNT - 1;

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
        writeProgram(cpu, 0, program);

        for (int i = 0; i < program.length; i++) {
            cpu.step();
        }

        assertEquals(42, cpu.readReg(5).value);
        assertEquals(42, cpu.readRamInt(new Register32(0x104)));
        assertEquals(67, cpu.readReg(8).value);
        assertEquals(12, cpu.readReg(PC).value);
    }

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

    @Test
    void rejectsUnalignedInstructionFetchBeforeExecuting() {
        Kernel32 cpu = new Kernel32();
        cpu.writeReg(6, new Register32(17));
        cpu.writeReg(7, new Register32(25));
        cpu.writeReg(PC, new Register32(2));
        writeProgram(cpu, 2, 0x007302B3); // add x5, x6, x7

        assertThrows(IllegalArgumentException.class, cpu::step);

        assertEquals(0, cpu.readReg(5).value);
        assertEquals(2, cpu.readReg(PC).value);
    }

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

    @Test
    void partialRamWritePreservesBitsOutsideItsWidth() {
        Kernel32 cpu = new Kernel32();
        var address = new Register32(0x100);
        cpu.writeRamShort(address, (short) 0xABCD);

        cpu.writeRamBits(address, new Register32(0x012), (byte) 9);

        assertEquals(0xAA12, Short.toUnsignedInt(cpu.readRamShort(address)));
        assertEquals(0x012, cpu.readRamBits(address, (byte) 9).value);
    }

    @ParameterizedTest
    @ValueSource(bytes = {0, 33})
    void rejectsInvalidRamBitWidths(byte width) {
        Kernel32 cpu = new Kernel32();
        var address = new Register32(0x100);

        assertThrows(IllegalArgumentException.class, () -> cpu.readRamBits(address, width));
        assertThrows(IllegalArgumentException.class,
                () -> cpu.writeRamBits(address, new Register32(1), width));
    }

    @ParameterizedTest(name = "BEQ with x7 = {0} advances the PC by {1}")
    @CsvSource({"17, 8", "25, 4"})
    void executesBranchTakenAndNotTaken(int rightOperand, int pcDelta) {
        Kernel32 cpu = new Kernel32();
        int start = 0x20;
        cpu.writeReg(PC, new Register32(start));
        cpu.writeReg(6, new Register32(17));
        cpu.writeReg(7, new Register32(rightOperand));
        writeProgram(cpu, start, 0x00730463); // beq x6, x7, +8

        cpu.step();

        assertEquals(start + pcDelta, cpu.readReg(PC).value);
    }

    @Test
    void jumpWritesTheReturnAddressAndSetsThePc() {
        Kernel32 cpu = new Kernel32();
        cpu.writeReg(PC, new Register32(0x20));
        writeProgram(cpu, 0x20, 0x008002EF); // jal x5, +8

        cpu.step();

        assertAll(
                () -> assertEquals(0x24, cpu.readReg(5).value, "return address"),
                () -> assertEquals(0x28, cpu.readReg(PC).value, "jump target")
        );
    }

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

    private static void writeProgram(Kernel32 cpu, int startAddress, int... program) {
        for (int i = 0; i < program.length; i++) {
            cpu.writeRamInt(new Register32(startAddress + i * Integer.BYTES), program[i]);
        }
    }
}
