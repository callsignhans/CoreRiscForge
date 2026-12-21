package coreforge;

import java.math.BigInteger;

/** Signed two's complement value. Constructors truncate results to XLEN. */
abstract class WideRegister<T extends WideRegister<T>> implements Register<T> {
  final BigInteger value;
  final int width;

  WideRegister(BigInteger bits, int width) {
    this.width = width;
    value = signed(bits, width);
  }

  static BigInteger mask(int bits) {
    return BigInteger.ONE.shiftLeft(bits).subtract(BigInteger.ONE);
  }

  static BigInteger signed(BigInteger v, int bits) {
    var sign = BigInteger.ONE.shiftLeft(bits - 1);
    return v.and(mask(bits)).xor(sign).subtract(sign);
  }

  abstract T make(BigInteger value);

  public T createFromSignImmutable(int v, int n) {
    return make(signed(BigInteger.valueOf(v), n));
  }

  public T createFromUnsignImmutable(int v) {
    return make(BigInteger.valueOf(Integer.toUnsignedLong(v)));
  }

  public byte compareZero() {
    return (byte) value.signum();
  }

  public byte getHightBit() {
    return (byte) (value.signum() >>> 31);
  }

  public int compareTo(Register<T> other) {
    return value.compareTo(other.getVal().value);
  }

  public T negate() {
    return make(value.negate());
  }

  public T not() {
    return make(value.not());
  }

  private int distance(Register<T> r) {
    return r.getVal().value.intValue() & (width - 1);
  }

  public T shiftLeft(Register<T> r) {
    return make(value.shiftLeft(distance(r)));
  }

  public T shiftRight(Register<T> r) {
    return make(value.shiftRight(distance(r)));
  }

  public T shiftRightUnsigned(Register<T> r) {
    return make(value.and(mask(width)).shiftRight(distance(r)));
  }

  public T add(Register<T> r) {
    return make(value.add(r.getVal().value));
  }

  public T subtract(Register<T> r) {
    return make(value.subtract(r.getVal().value));
  }

  public T multiply(Register<T> r) {
    return make(value.multiply(r.getVal().value));
  }

  public T divide(Register<T> r) {
    return make(value.divide(r.getVal().value));
  }

  public T modulus(Register<T> r) {
    return make(value.remainder(r.getVal().value));
  }

  public T and(Register<T> r) {
    return make(value.and(r.getVal().value));
  }

  public T or(Register<T> r) {
    return make(value.or(r.getVal().value));
  }

  public T xor(Register<T> r) {
    return make(value.xor(r.getVal().value));
  }
}
