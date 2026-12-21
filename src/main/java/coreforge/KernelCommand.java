package coreforge;

/**
 * Provides the register and memory operations used by instructions.
 *
 * @param <T> register implementation used by the kernel
 */
public interface KernelCommand<T extends Register<T>> {
  /** Total register slots, with the program counter in the last slot. */
  int REGISTER_COUNT = 33;

  /** Instruction alignment in bytes. */
  default int alignment() {
    return 4;
  }

  /** Size of the instruction currently executing. */
  default int instructionSize() {
    return 4;
  }

  /** Number of bits in an integer register. */
  default int xlen() {
    return 32;
  }

  /**
   * Reads a register.
   *
   * @param num register index
   * @return register at the given index
   */
  T readReg(int num);

  /**
   * Replaces a register value. Writing the last slot during an instruction sets the next program
   * counter.
   *
   * @param num register index
   */
  void writeReg(int num, T val);

  /**
   * Reads a 8-bit value from memory.
   *
   * @param num starting byte address
   * @return value read from 1 consecutive byte
   */
  byte readRamByte(Register<T> num);

  /**
   * Reads a 16-bit value from memory.
   *
   * @param num starting byte address
   * @return value read from 2 consecutive bytes
   */
  short readRamShort(Register<T> num);

  /**
   * Reads a 32-bit value from memory.
   *
   * @param num starting byte address
   * @return value read from 4 consecutive bytes
   */
  int readRamInt(Register<T> num);

  /**
   * Reads a 64-bit value from memory.
   *
   * @param num starting byte address
   * @return value read from 8 consecutive bytes
   */
  long readRamLong(Register<T> num);

  /**
   * Writes a 8-bit value to memory.
   *
   * @param num starting byte address
   * @param val value to store
   */
  void writeRamByte(Register<T> num, byte val);

  /**
   * Writes a 16-bit value to memory.
   *
   * @param num starting byte address
   * @param val value to store
   */
  void writeRamShort(Register<T> num, short val);

  /**
   * Writes a 32-bit value to memory.
   *
   * @param num starting byte address
   * @param val value to store
   */
  void writeRamInt(Register<T> num, int val);

  /**
   * Writes a 64-bit value to memory.
   *
   * @param num starting byte address
   * @param val value to store
   */
  void writeRamLong(Register<T> num, long val);

  /**
   * Writes a countBits bits value to memory.
   *
   * @param num starting byte address
   * @param val value to store
   * @param countBits count bits to store
   */
  void writeRamBits(Register<T> num, T val, byte countBits);

  /**
   * Reads a countBits-bit value from memory.
   *
   * @param num starting byte address
   * @param countBits count bits to read
   * @return value read from countBits bits in format Register
   */
  T readRamBits(Register<T> num, byte countBits);
}
