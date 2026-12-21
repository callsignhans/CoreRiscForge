package coreforge;

/** RV128 hart with selectable ISA extensions. */
public final class Kernel128 extends Kernel<Register128> {
  public Kernel128() {
    this("");
  }

  public Kernel128(String extensions) {
    super(128, extensions, Register128::new, Register128::signedValue);
  }
}
