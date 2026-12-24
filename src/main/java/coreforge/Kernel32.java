package coreforge;

/** RV32 hart with selectable ISA extensions. */
public class Kernel32 extends Kernel<Register32> {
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
}
