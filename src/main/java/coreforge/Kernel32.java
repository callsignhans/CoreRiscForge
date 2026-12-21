package coreforge;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Provides 32 integer registers, a program counter, and debugger access for RV32. RAM is
 * byte-addressed and little-endian. Unwritten addresses read as zero. Bit-width accesses use the
 * low 1 to 32 bits and preserve unwritten bits.
 */
public class Kernel32 extends Kernel<Register32> implements KernelDebug {
  /** Initializes the integer registers and the program counter to zero. */
  public Kernel32() {
    this("");
  }

  public Kernel32(String extensions) {
    super(
        32,
        extensions,
        v -> new Register32(v.intValue()),
        r -> java.math.BigInteger.valueOf(r.value));
  }

  public int getNumberPC() {
    return REGISTER_COUNT - 1;
  }

  /**
   * Fetches and executes one RV32I instruction at the current program counter. Advances the program
   * counter by four bytes if the instruction leaves it unwritten.
   */
  public void step() {
    super.step();
  }

  @Override
  public List<RegisterValue> dumpRegisters() {
    List<RegisterValue> values = new ArrayList<>(REGISTER_COUNT);
    for (int index = 0; index < REGISTER_COUNT; index++) {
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

    return IntStream.range(0, count)
        .mapToObj(
            index -> {
              long address = startAddress + (long) index * cellSize;
              int addressBits = (int) address;
              long value =
                  switch (width) {
                    case BYTE -> Byte.toUnsignedLong(readRamByte(new Register32(addressBits)));
                    case SHORT -> Short.toUnsignedLong(readRamShort(new Register32(addressBits)));
                    case INT -> Integer.toUnsignedLong(readRamInt(new Register32(addressBits)));
                    case LONG -> readRamLong(new Register32(addressBits));
                  };
              return new MemoryCell(address, value);
            });
  }

  private static final long ADDRESS_SPACE_SIZE = 1L << 32;
}
