package coreforge;

/**
 * Represents a 32-bit register value. Addition is implemented. The remaining arithmetic, bitwise,
 * and comparison methods are stubs.
 */
public class Register32 implements Register<Register32> {

  int value;

  /**
   * Creates a register with the given bit pattern.
   *
   * @param val initial 32-bit value
   */
  public Register32(int val) {
    value = val;
  }

  @Override
  public Register<Register32> createFromUnsignImmutable(int immutable) {
    return new Register32(immutable);
  }

  @Override
  public Register<Register32> createFromSignImmutable(int immutable, int shiftAligment) {
    int mask = -1 >>> 32 - shiftAligment;
    immutable = immutable & mask;
    if (immutable >> shiftAligment - 1 == 0b1) {
      immutable = immutable | (-1 ^ mask);
    }
    return new Register32(immutable);
  }

  @Override
  public Register32 getVal() {
    return this;
  }

  @Override
  public Register<Register32> add(Register<Register32> other) {
    return new Register32(this.value + other.getVal().value);
  }

  @Override
  public Register<Register32> subtract(Register<Register32> other) {
    return new Register32(this.value - other.getVal().value);
  }

  @Override
  public Register<Register32> multiply(Register<Register32> other) {
    return new Register32(this.value * other.getVal().value);
  }

  @Override
  public Register<Register32> divide(Register<Register32> other) {
    return new Register32(this.value / other.getVal().value);
  }

  @Override
  public Register<Register32> modulus(Register<Register32> other) {
    return new Register32(this.value % other.getVal().value);
  }

  @Override
  public Register<Register32> negate() {
    return new Register32(this.value * -1);
  }

  @Override
  public Register<Register32> and(Register<Register32> other) {
    return new Register32(this.value & other.getVal().value);
  }

  @Override
  public Register<Register32> or(Register<Register32> other) {
    return new Register32(this.value | other.getVal().value);
  }

  @Override
  public Register<Register32> xor(Register<Register32> other) {
    return new Register32(this.value ^ other.getVal().value);
  }

  @Override
  public Register<Register32> not() {
    return new Register32(~this.value);
  }

  @Override
  public Register<Register32> shiftLeft(Register<Register32> places) {
    return new Register32(this.value << places.getVal().value);
  }

  @Override
  public Register<Register32> shiftRight(Register<Register32> places) {
    return new Register32(this.value >> places.getVal().value);
  }

  @Override
  public Register<Register32> shiftRightUnsigned(Register<Register32> places) {
    return new Register32(this.value >>> places.getVal().value);
  }

  @Override
  public int compareTo(Register<Register32> place) {
    if (this.value < place.getVal().value) {
      return -1;
    } else if (this.value > place.getVal().value) {
      return 1;
    }
    return 0;
  }

  @Override
  public byte compareZero() {
    if (value > 0) {
      return 1;
    } else if (value < 0) {
      return -1;
    }
    return 0;
  }

  @Override
  public byte getHightBit() {
    return (byte) (value >>> 31);
  }
}
