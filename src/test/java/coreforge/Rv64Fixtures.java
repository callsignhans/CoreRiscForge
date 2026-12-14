package coreforge;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal 64-bit register and kernel test fixture for exercising RV64I commands while {@link
 * Kernel64} and {@link Register64} are unimplemented.
 */
final class Rv64Fixtures {
  static final int PC = KernelCommand.REGISTER_COUNT - 1;
  static final long START = 0x40L;
  static final long DATA = 0x100L;
  static final List<String> RV64_PACKAGES = List.of("RV32I", "RV64I");

  static FakeKernel64 cpuWithInstruction(String encoding) {
    FakeKernel64 cpu = new FakeKernel64();
    cpu.writeReg(PC, new FakeRegister64(START));
    cpu.writeRamInt(new FakeRegister64(START), Integer.parseUnsignedInt(encoding, 16));
    return cpu;
  }

  static final class FakeRegister64 implements Register<FakeRegister64> {
    final long value;

    FakeRegister64(long value) {
      this.value = value;
    }

    @Override
    public Register<FakeRegister64> createFromSignImmutable(int immutable, int shiftAlignment) {
      long mask = -1L >>> (Long.SIZE - shiftAlignment);
      long extended = Integer.toUnsignedLong(immutable) & mask;
      if ((extended >>> (shiftAlignment - 1)) == 1L) {
        extended |= ~mask;
      }
      return new FakeRegister64(extended);
    }

    @Override
    public Register<FakeRegister64> createFromUnsignImmutable(int immutable) {
      return new FakeRegister64(Integer.toUnsignedLong(immutable));
    }

    @Override
    public FakeRegister64 getVal() {
      return this;
    }

    @Override
    public byte compareZero() {
      return (byte) Long.compare(value, 0L);
    }

    @Override
    public byte getHightBit() {
      return (byte) (value >>> 63);
    }

    @Override
    public Register<FakeRegister64> add(Register<FakeRegister64> other) {
      return new FakeRegister64(this.value + other.getVal().value);
    }

    @Override
    public Register<FakeRegister64> subtract(Register<FakeRegister64> other) {
      return new FakeRegister64(this.value - other.getVal().value);
    }

    @Override
    public Register<FakeRegister64> multiply(Register<FakeRegister64> other) {
      return new FakeRegister64(this.value * other.getVal().value);
    }

    @Override
    public Register<FakeRegister64> divide(Register<FakeRegister64> other) {
      return new FakeRegister64(this.value / other.getVal().value);
    }

    @Override
    public Register<FakeRegister64> modulus(Register<FakeRegister64> other) {
      return new FakeRegister64(this.value % other.getVal().value);
    }

    @Override
    public Register<FakeRegister64> negate() {
      return new FakeRegister64(-this.value);
    }

    @Override
    public Register<FakeRegister64> and(Register<FakeRegister64> other) {
      return new FakeRegister64(this.value & other.getVal().value);
    }

    @Override
    public Register<FakeRegister64> or(Register<FakeRegister64> other) {
      return new FakeRegister64(this.value | other.getVal().value);
    }

    @Override
    public Register<FakeRegister64> xor(Register<FakeRegister64> other) {
      return new FakeRegister64(this.value ^ other.getVal().value);
    }

    @Override
    public Register<FakeRegister64> not() {
      return new FakeRegister64(~this.value);
    }

    @Override
    public Register<FakeRegister64> shiftLeft(Register<FakeRegister64> places) {
      return new FakeRegister64(this.value << places.getVal().value);
    }

    @Override
    public Register<FakeRegister64> shiftRight(Register<FakeRegister64> places) {
      return new FakeRegister64(this.value >> places.getVal().value);
    }

    @Override
    public Register<FakeRegister64> shiftRightUnsigned(Register<FakeRegister64> places) {
      return new FakeRegister64(this.value >>> places.getVal().value);
    }

    @Override
    public int compareTo(Register<FakeRegister64> other) {
      return Long.compare(this.value, other.getVal().value);
    }
  }

  static final class FakeKernel64 implements KernelCommand<FakeRegister64> {
    private boolean pcWritten;
    private final Decoder<FakeRegister64> decoder;
    private final List<FakeRegister64> regs = new ArrayList<>();
    private final Map<Long, Byte> ram = new HashMap<>();

    FakeKernel64() {
      for (int i = 0; i < REGISTER_COUNT; i++) {
        regs.add(new FakeRegister64(0L));
      }
      decoder = new Decoder<>(this, RV64_PACKAGES);
    }

    void step() {
      FakeRegister64 pc = readReg(PC);
      long currentAddress = pc.value;
      if ((currentAddress & 3L) != 0L) {
        throw new IllegalArgumentException(
            "Unaligned instruction address: 0x" + Long.toHexString(currentAddress));
      }
      int instruction = readRamInt(pc);
      var command = decoder.parse(ByteBuffer.allocate(Integer.BYTES).putInt(instruction).array());
      pcWritten = false;
      command.startPrecondition();
      command.startAction();
      if (!pcWritten) {
        regs.set(PC, new FakeRegister64(currentAddress + Integer.BYTES));
      }
    }

    @Override
    public FakeRegister64 readReg(int num) {
      return regs.get(num);
    }

    @Override
    public void writeReg(int num, FakeRegister64 val) {
      if (num != 0) {
        regs.set(num, val);
        if (num == PC) {
          pcWritten = true;
        }
      }
    }

    @Override
    public byte readRamByte(Register<FakeRegister64> num) {
      return (byte) readRam(num, Byte.SIZE);
    }

    @Override
    public short readRamShort(Register<FakeRegister64> num) {
      return (short) readRam(num, Short.SIZE);
    }

    @Override
    public int readRamInt(Register<FakeRegister64> num) {
      return (int) readRam(num, Integer.SIZE);
    }

    @Override
    public long readRamLong(Register<FakeRegister64> num) {
      return readRam(num, Long.SIZE);
    }

    @Override
    public void writeRamByte(Register<FakeRegister64> num, byte val) {
      writeRam(num, val, Byte.SIZE);
    }

    @Override
    public void writeRamShort(Register<FakeRegister64> num, short val) {
      writeRam(num, val, Short.SIZE);
    }

    @Override
    public void writeRamInt(Register<FakeRegister64> num, int val) {
      writeRam(num, val, Integer.SIZE);
    }

    @Override
    public void writeRamLong(Register<FakeRegister64> num, long val) {
      writeRam(num, val, Long.SIZE);
    }

    @Override
    public void writeRamBits(Register<FakeRegister64> num, FakeRegister64 val, byte countBits) {
      if (countBits < 1 || countBits > Long.SIZE) {
        throw new IllegalArgumentException("Register access requires 1 to 64 bits");
      }
      writeRam(num, val.value, countBits);
    }

    @Override
    public FakeRegister64 readRamBits(Register<FakeRegister64> num, byte countBits) {
      if (countBits < 1 || countBits > Long.SIZE) {
        throw new IllegalArgumentException("Register access requires 1 to 64 bits");
      }
      return new FakeRegister64(readRam(num, countBits));
    }

    private long readRam(Register<FakeRegister64> address, int bitCount) {
      long start = address.getVal().value;
      long value = 0L;
      for (int bit = 0; bit < bitCount; bit += Byte.SIZE) {
        long nextByte = Byte.toUnsignedLong(ram.getOrDefault(start + bit / Byte.SIZE, (byte) 0));
        value |= nextByte << bit;
      }
      return bitCount == Long.SIZE ? value : value & (-1L >>> (Long.SIZE - bitCount));
    }

    private void writeRam(Register<FakeRegister64> address, long value, int bitCount) {
      long start = address.getVal().value;
      for (int bit = 0; bit < bitCount; bit += Byte.SIZE) {
        long currentAddress = start + bit / Byte.SIZE;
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
  }
}
