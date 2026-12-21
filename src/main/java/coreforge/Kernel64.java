package coreforge;

/** RV64 hart with selectable ISA extensions. */
public final class Kernel64 extends Kernel<Register64> {
  public Kernel64() {
    this("");
  }

  public Kernel64(String extensions) {
    super(64, extensions, Register64::new, Register64::signedValue);
  }
}
