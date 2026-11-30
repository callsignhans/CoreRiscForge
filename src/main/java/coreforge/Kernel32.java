package coreforge;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Provides a 32-register kernel and debugger access for RV32.
 * Memory reads currently return zero and memory writes have no effect.
 */
public class Kernel32 implements KernelCommand<Register32>, KernelDebug {
    List<Register32> regs = new ArrayList<>();

    /**
     * Creates 32 registers initialized to their indices.
     */
    public Kernel32() {
        for (int i = 0; i < 32; i++) {
            regs.add(new Register32(i));
        }
    }

    @Override
    public List<RegisterValue> dumpRegisters() {
        List<RegisterValue> values = new ArrayList<>(regs.size());
        for (int index = 0; index < regs.size(); index++) {
            values.add(new RegisterValue(index, Integer.toUnsignedLong(readReg(index).value)));
        }
        return List.copyOf(values);
    }

    @Override
    public Stream<MemoryCell> dumpMemory(long startAddress, int count, DumpWidth width) {
        int cellSize = width.bytes();
        long byteCount = (long) count * cellSize;
        long addressSpaceSize = 1L << Integer.SIZE;
        if (startAddress < 0 || count < 0 || startAddress > addressSpaceSize - byteCount) {
            throw new IllegalArgumentException("Dump exceeds the RV32 address range");
        }

        return IntStream.range(0, count).mapToObj(index -> {
            long address = startAddress + (long) index * cellSize;
            int addressBits = (int) address;
            long value = switch (width) {
                case BYTE -> Byte.toUnsignedLong(readRamByte(new Register32(addressBits)));
                case SHORT -> Short.toUnsignedLong(readRamShort(new Register32(addressBits)));
                case INT -> Integer.toUnsignedLong(readRamInt(new Register32(addressBits)));
                case LONG -> readRamLong(new Register32(addressBits));
            };
            return new MemoryCell(address, value);
        });
    }

    @Override
    public Register32 readReg(int num) {
        return regs.get(num);
    }

    @Override
    public void writeReg(int num, Register32 val) {
        regs.set(num, val);
    }

    @Override
    public byte readRamByte(Register32 num) {
        return 0;
    }

    @Override
    public short readRamShort(Register32 num) {
        return 0;
    }

    @Override
    public int readRamInt(Register32 num) {
        return 0;
    }

    @Override
    public long readRamLong(Register32 num) {
        return 0;
    }

    @Override
    public void writeRamByte(Register32 num, byte val) {

    }

    @Override
    public void writeRamShort(Register32 num, short val) {

    }

    @Override
    public void writeRamInt(Register32 num, int val) {

    }

    @Override
    public void writeRamLong(Register32 num, long val) {

    }

    @Override
    public void writeRamBits(Register32 num, Register32 val, byte countBits) {

    }

    @Override
    public Register32 readRamBits(Register32 num, byte countBits) {
        return null;
    }
}
