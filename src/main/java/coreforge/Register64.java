package coreforge;

import java.math.BigInteger;

/** Immutable RV64 integer register. */
public final class Register64 extends WideRegister<Register64> {
  public Register64(long value) {
    this(BigInteger.valueOf(value));
  }

  public Register64(BigInteger value) {
    super(value, 64);
  }

  Register64 make(BigInteger value) {
    return new Register64(value);
  }

  public Register64 getVal() {
    return this;
  }

  /** Returns the signed register value without narrowing. */
  public BigInteger signedValue() {
    return value;
  }
}
