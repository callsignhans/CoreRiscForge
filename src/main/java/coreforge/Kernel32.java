package coreforge;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Provides 32 integer registers, a program counter, and debugger access for RV32.
 * RAM is byte-addressed and little-endian. Unwritten addresses read as zero.
 * Bit-width accesses use the low 1 to 32 bits and preserve unwritten bits.
 */
public class Kernel32 implements KernelCommand<Register32>, KernelDebug {
    private static final long ADDRESS_SPACE_SIZE = 1L << Integer.SIZE;

    List<Register32> regs = new ArrayList<>();
    private final Map<Integer, Byte> ram = new HashMap<>();
    private Decoder<Register32> decoder;
    private boolean pcWritten;

    /**
     * Initializes the integer registers and the program counter to zero.
     */
    public Kernel32() {
        for (int i = 0; i < REGISTER_COUNT; i++) {
            regs.add(new Register32(0));
        }
    }

    /**
     * Fetches and executes one RV32I instruction at the current program counter.
     * Advances the program counter by four bytes if the instruction leaves it unwritten.
     */
    public void step() {
        int pcSlot = REGISTER_COUNT - 1;
        Register32 pc = readReg(pcSlot);
        int currentAddress = pc.value;
        if (currentAddress % Integer.BYTES != 0) {
            throw new IllegalArgumentException("Unaligned instruction address: 0x"
                    + Integer.toHexString(currentAddress));
        }

        if (decoder == null) {
            decoder = new Decoder<>(this, List.of("RV32I"));
        }
        int instruction = readRamInt(pc);
        var command = decoder.parse(ByteBuffer.allocate(Integer.BYTES).putInt(instruction).array());

        pcWritten = false;
        command.startPrecondition();
        command.startAction();
        if (!pcWritten) {
            regs.set(pcSlot, new Register32(currentAddress + Integer.BYTES));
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
        if (startAddress < 0 || count < 0 || startAddress > ADDRESS_SPACE_SIZE - byteCount) {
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
        if (num != 0) {
            regs.set(num, val);
            if (num == REGISTER_COUNT - 1) {
                pcWritten = true;
            }
        }
    }

    @Override
    public byte readRamByte(Register<Register32> address) {
        return (byte) readRam(address, Byte.SIZE);
    }

    @Override
    public short readRamShort(Register<Register32> address) {
        return (short) readRam(address, Short.SIZE);
    }

    @Override
    public int readRamInt(Register<Register32> address) {
        return (int) readRam(address, Integer.SIZE);
    }

    @Override
    public long readRamLong(Register<Register32> address) {
        return readRam(address, Long.SIZE);
    }

    @Override
    public void writeRamByte(Register<Register32> address, byte val) {
        writeRam(address, val, Byte.SIZE);
    }

    @Override
    public void writeRamShort(Register<Register32> address, short val) {
        writeRam(address, val, Short.SIZE);
    }

    @Override
    public void writeRamInt(Register<Register32> address, int val) {
        writeRam(address, val, Integer.SIZE);
    }

    @Override
    public void writeRamLong(Register<Register32> address, long val) {
        writeRam(address, val, Long.SIZE);
    }

    @Override
    public void writeRamBits(Register<Register32> address, Register32 val, byte countBits) {
        checkRegisterWidth(countBits);
        writeRam(address, val.value, countBits);
    }

    @Override
    public Register32 readRamBits(Register<Register32> address, byte countBits) {
        checkRegisterWidth(countBits);
        return new Register32((int) readRam(address, countBits));
    }

    private long readRam(Register<Register32> address, int bitCount) {
        int start = checkedRamAddress(address, bitCount);
        long value = 0;
        for (int bit = 0; bit < bitCount; bit += Byte.SIZE) {
            long nextByte = Byte.toUnsignedLong(ram.getOrDefault(start + bit / Byte.SIZE, (byte) 0));
            value |= nextByte << bit;
        }
        return value & (-1L >>> (Long.SIZE - bitCount));
    }

    private void writeRam(Register<Register32> address, long value, int bitCount) {
        int start = checkedRamAddress(address, bitCount);
        for (int bit = 0; bit < bitCount; bit += Byte.SIZE) {
            int currentAddress = start + bit / Byte.SIZE;
            int nextByte = (int) (value >>> bit);
            int remainingBits = bitCount - bit;
            if (remainingBits < Byte.SIZE) {
                int mask = (1 << remainingBits) - 1;
                int oldByte = Byte.toUnsignedInt(ram.getOrDefault(currentAddress, (byte) 0));
                nextByte = (oldByte & ~mask) | (nextByte & mask);
            }
            ram.put(currentAddress, (byte) nextByte);
        }
    }

    private static int checkedRamAddress(Register<Register32> address, int bitCount) {
        int start = address.getVal().value;
        int byteCount = (bitCount + Byte.SIZE - 1) / Byte.SIZE;
        if (Integer.toUnsignedLong(start) + byteCount > ADDRESS_SPACE_SIZE) {
            throw new IllegalArgumentException("Memory access exceeds the RV32 address range");
        }
        return start;
    }

    private static void checkRegisterWidth(int bitCount) {
        if (bitCount < 1 || bitCount > Integer.SIZE) {
            throw new IllegalArgumentException("Register access requires 1 to 32 bits");
        }
    }
}
