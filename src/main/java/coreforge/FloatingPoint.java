package coreforge;

import static coreforge.Extensions.illegal;
import static coreforge.WideRegister.*;
import static java.math.BigInteger.*;

import java.math.*;

/** F/D register file, floating-point CSRs and arithmetic for a single hart. */
final class FloatingPoint {
  final long[] regs = new long[32];
  int csr;
  private static final int NV = 16, DZ = 8, OF = 4, UF = 2, NX = 1;

  void control(Kernel<?> k, int w) {
    k.require("F");
    int id = w >>> 20, fn = w >>> 12 & 7, r = w >>> 15 & 31;
    int shift = id == 2 ? 5 : 0;
    int mask =
        switch (id) {
          case 1 -> 31;
          case 2 -> 7;
          case 3 -> 255;
          default -> throw illegal();
        };
    int old = csr >> shift & mask, src = fn >= 4 ? r : k.x(r).intValue();
    int next =
        switch (fn & 3) {
          case 1 -> src;
          case 2 -> old | src;
          case 3 -> old & ~src;
          default -> throw illegal();
        };
    csr = csr & ~(mask << shift) | (next & mask) << shift;
    k.set(w >>> 7 & 31, valueOf(old));
  }

  private static long raw(double v, boolean dbl) {
    return dbl
        ? Double.doubleToLongBits(v)
        : 0xffffffff00000000L | Integer.toUnsignedLong(Float.floatToIntBits((float) v));
  }

  private long read(int r, boolean dbl) {
    return !dbl && regs[r] >>> 32 != 0xffffffffL ? raw(Double.NaN, false) : regs[r];
  }

  private static double number(long v, boolean dbl) {
    return dbl ? Double.longBitsToDouble(v) : Float.intBitsToFloat((int) v);
  }

  private static int classify(long bits, boolean dbl) {
    double v = number(bits, dbl);
    if (Double.isNaN(v)) return (bits & (dbl ? 1L << 51 : 1L << 22)) == 0 ? 256 : 512;
    int kind =
        Double.isInfinite(v)
            ? 0
            : v == 0 ? 3 : Math.abs(v) < (dbl ? Double.MIN_NORMAL : Float.MIN_NORMAL) ? 2 : 1;
    return 1 << ((bits & (dbl ? Long.MIN_VALUE : 1L << 31)) != 0 ? kind : 7 - kind);
  }

  private int rounding(int f) {
    int mode = f == 7 ? csr >> 5 : f;
    if (mode > 4) throw illegal();
    return mode;
  }

  void execute(Kernel<?> k, int w) {
    k.require("F");
    int op = w & 127,
        d = w >>> 7 & 31,
        f = w >>> 12 & 7,
        r = w >>> 15 & 31,
        s = w >>> 20 & 31,
        t = w >>> 27;
    if (op == 7 || op == 39) {
      if (f != 2 && f != 3) throw illegal();
      if (f == 3) k.require("D");
      int offset = op == 7 ? w >> 20 : (w >> 25 << 5) | d;
      var addr = k.x(r).add(valueOf(offset)).and(k.limit);
      if (op == 7) regs[d] = k.load(addr, 1 << f).longValue() | (f == 2 ? 0xffffffff00000000L : 0);
      else k.store(addr, 1 << f, valueOf(regs[s]));
      return;
    }
    int fmt = w >>> 25 & 3;
    if (fmt > 1) throw illegal();
    boolean dbl = fmt == 1;
    if (dbl) k.require("D");
    long x = read(r, dbl),
        y = read(s, dbl),
        z = read(t, dbl),
        sign = dbl ? Long.MIN_VALUE : 1L << 31;
    double a = number(x, dbl), b = number(y, dbl), c = number(z, dbl);
    int cx = classify(x, dbl), cy = classify(y, dbl);
    boolean snan = cx == 256 || cy == 256;
    int fn = op == 83 ? t : -1;
    switch (fn) {
      case 4 -> {
        long newSign =
            switch (f) {
              case 0 -> y;
              case 1 -> ~y;
              case 2 -> x ^ y;
              default -> throw illegal();
            };
        regs[d] = x & ~sign | newSign & sign;
      }
      case 5 -> {
        if (f > 1) throw illegal();
        if (snan) csr |= NV;
        regs[d] =
            raw(
                Double.isNaN(a)
                    ? b
                    : Double.isNaN(b) ? a : f == 0 ? Math.min(a, b) : Math.max(a, b),
                dbl);
      }
      case 20 -> {
        boolean result =
            switch (f) {
              case 0 -> a <= b;
              case 1 -> a < b;
              case 2 -> a == b;
              default -> throw illegal();
            };
        if (snan || f != 2 && (Double.isNaN(a) || Double.isNaN(b))) csr |= NV;
        k.set(d, result ? ONE : ZERO);
      }
      case 28 -> {
        if (s != 0 || f > 1 || f == 0 && dbl && k.xlen() < 64) throw illegal();
        k.set(d, valueOf(f == 1 ? cx : dbl ? regs[r] : (int) regs[r]));
      }
      case 30 -> {
        if (s != 0 || f != 0 || dbl && k.xlen() < 64) throw illegal();
        regs[d] = k.x(r).longValue() | (dbl ? 0 : 0xffffffff00000000L);
      }
      case 24, 26 -> {
        int mode = rounding(f), width = 32 << (s >> 1);
        if (s > 5 || width > k.xlen()) throw illegal();
        boolean unsigned = (s & 1) == 1;
        if (fn == 24) k.set(d, signed(integer(a, width, unsigned, mode), width));
        else {
          var v = unsigned ? k.x(r).and(mask(width)) : signed(k.x(r), width);
          regs[d] = round(new BigDecimal(v), dbl, mode);
        }
      }
      case 8 -> {
        if (s != 1 - fmt) throw illegal();
        k.require("D");
        int mode = rounding(f);
        long src = read(r, !dbl);
        if (classify(src, !dbl) == 256) csr |= NV;
        double v = number(src, !dbl);
        regs[d] = !Double.isFinite(v) || v == 0 ? raw(v, dbl) : round(new BigDecimal(v), dbl, mode);
      }
      default -> {
        int mode = rounding(f);
        if (fn == 11 && s != 0) throw illegal();
        boolean fused = fn == -1;
        if (fused) {
          if ((op & 8) != 0) a = -a;
          if (op == 71 || op == 79) c = -c;
        }
        double result =
            switch (fn) {
              case -1 -> Math.fma(a, b, c);
              case 0 -> a + b;
              case 1 -> a - b;
              case 2 -> a * b;
              case 3 -> a / b;
              case 11 -> Math.sqrt(a);
              default -> throw illegal();
            };
        boolean invalid = cx == 256 || fn != 11 && cy == 256 || fused && classify(z, dbl) == 256;
        if (Double.isNaN(result)) {
          boolean nan = Double.isNaN(a) || fn != 11 && Double.isNaN(b) || fused && Double.isNaN(c);
          invalid |=
              !nan || fused && (a == 0 && Double.isInfinite(b) || b == 0 && Double.isInfinite(a));
        }
        if (invalid) csr |= NV;
        if (fn == 3 && b == 0 && Double.isFinite(a) && a != 0) csr |= DZ;
        if (!Double.isFinite(a)
            || fn != 11 && !Double.isFinite(b)
            || fused && !Double.isFinite(c)
            || fn == 3 && b == 0
            || fn == 11 && a < 0) {
          regs[d] = raw(result, dbl);
          return;
        }
        BigDecimal left = new BigDecimal(a), right = fn == 11 ? BigDecimal.ZERO : new BigDecimal(b);
        BigDecimal exact =
            switch (fn) {
              case -1 -> left.multiply(right).add(new BigDecimal(c));
              case 0 -> left.add(right);
              case 1 -> left.subtract(right);
              case 2 -> left.multiply(right);
              case 3 -> left.divide(right, PRECISION);
              default -> left.sqrt(PRECISION);
            };
        if (exact.signum() == 0) {
          boolean cancellation =
              switch (fn) {
                case 0 -> Math.copySign(1, a) != Math.copySign(1, b);
                case 1 -> Math.copySign(1, a) == Math.copySign(1, b);
                case -1 -> Math.copySign(1, a * b) != Math.copySign(1, c);
                default -> false;
              };
          regs[d] = raw(mode == 2 && cancellation ? -0.0 : result, dbl);
        } else regs[d] = round(exact, dbl, mode);
      }
    }
  }

  // More than twice the binary64 significand precision separates a ratio or square root from a
  // midpoint.
  private static final MathContext PRECISION = new MathContext(120);

  private BigInteger integer(double v, int n, boolean unsigned, int mode) {
    BigInteger min = unsigned ? ZERO : ONE.shiftLeft(n - 1).negate(),
        max = mask(unsigned ? n : n - 1);
    if (!Double.isFinite(v)) {
      csr |= NV;
      return v < 0 ? min : max;
    }
    var src = new BigDecimal(v);
    var rounded =
        src.setScale(
                0,
                switch (mode) {
                  case 0 -> RoundingMode.HALF_EVEN;
                  case 1 -> RoundingMode.DOWN;
                  case 2 -> RoundingMode.FLOOR;
                  case 3 -> RoundingMode.CEILING;
                  default -> RoundingMode.HALF_UP;
                })
            .toBigInteger();
    if (rounded.compareTo(min) < 0 || rounded.compareTo(max) > 0) {
      csr |= NV;
      return rounded.max(min).min(max);
    }
    if (src.compareTo(new BigDecimal(rounded)) != 0) csr |= NX;
    return rounded;
  }

  private long round(BigDecimal exact, boolean dbl, int mode) {
    boolean negative = exact.signum() < 0;
    exact = exact.abs();
    double nearest = dbl ? exact.doubleValue() : exact.floatValue();
    double max = dbl ? Double.MAX_VALUE : Float.MAX_VALUE;
    boolean down = mode == 1 || mode == (negative ? 3 : 2), up = mode == (negative ? 2 : 3);
    if (Double.isInfinite(nearest)) {
      BigDecimal threshold = new BigDecimal(ONE.shiftLeft(dbl ? 1024 : 128));
      if (!down || exact.compareTo(threshold) >= 0) csr |= OF;
      csr |= NX;
      if (down) nearest = max;
    } else {
      var rounded = new BigDecimal(nearest);
      int cmp = exact.compareTo(rounded);
      if (cmp != 0) {
        csr |= NX;
        if (cmp < 0 && down)
          nearest = dbl ? Math.nextDown(nearest) : Math.nextDown((float) nearest);
        if (cmp > 0) {
          double next = dbl ? Math.nextUp(nearest) : Math.nextUp((float) nearest);
          if (up
              || mode == 4
                  && Double.isFinite(next)
                  && exact.add(exact).compareTo(rounded.add(new BigDecimal(next))) == 0)
            nearest = next;
        }
        if (Double.isInfinite(nearest)) csr |= OF;
        if (nearest < (dbl ? Double.MIN_NORMAL : Float.MIN_NORMAL)) csr |= UF;
      }
    }
    return raw(negative ? -nearest : nearest, dbl);
  }
}
