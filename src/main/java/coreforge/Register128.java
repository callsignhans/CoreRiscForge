package coreforge;

import java.math.BigInteger;

/** Immutable RV128 integer register. */
public final class Register128 extends WideRegister<Register128> {
  public Register128(long value) {
    this(BigInteger.valueOf(value));
  }

  public Register128(BigInteger value) {
    super(value, 128);
  }

  Register128 make(BigInteger value) {
    return new Register128(value);
  }

  public Register128 getVal() {
    return this;
  }

  /** Returns the signed register value without narrowing. */
  public BigInteger signedValue() {
    return value;
  }
}
