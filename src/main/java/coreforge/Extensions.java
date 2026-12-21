package coreforge;

import static coreforge.WideRegister.*;
import static java.math.BigInteger.*;

import java.math.BigInteger;

/** Decodes extended opcodes before the base format lookup, including shared OP encodings. */
final class Extensions {
  private Extensions() {}

  static IllegalArgumentException illegal() {
    return new IllegalArgumentException("Reserved instruction");
  }

  static boolean execute(Kernel<?> k, int w) {
    int op = w & 127,
        d = w >>> 7 & 31,
        f = w >>> 12 & 7,
        r = w >>> 15 & 31,
        s = w >>> 20 & 31,
        h = w >>> 25,
        n = k.xlen();
    var a = k.x(r);
    var b = k.x(s);
    switch (op) {
      case 7, 39, 67, 71, 75, 79, 83 -> k.fp.execute(k, w);
      case 115 -> {
        if (f == 0) return false;
        k.fp.control(k, w);
      }
      case 47 -> atomic(k, w, a, b, d, f);
      case 15, 3, 35 -> {
        if (w == 0x100f) return true;
        if (n != 128) return false;
        var addr = a.add(valueOf(w >> 20)).and(k.limit);
        if (op == 15 && f == 2) k.set(d, k.load(addr, 16));
        else if (op == 35 && f == 4)
          k.store(a.add(valueOf((w >> 25 << 5) | d)).and(k.limit), 16, b);
        else if (op == 3 && f == 7) k.set(d, k.load(addr, 8));
        else if (op == 3 && f == 3) k.set(d, signed(k.load(addr, 8), 64));
        else return false;
      }
      case 51, 59, 123, 19, 27, 91 -> {
        int width =
            switch (op) {
              case 59, 27 -> 32;
              case 123, 91 -> 64;
              default -> n;
            };
        if ((op == 59 || op == 27) && n < 64 || (op == 123 || op == 91) && n != 128)
          throw illegal();
        boolean immediate = (op & 32) == 0;
        BigInteger result;
        if (!immediate && h == 1) {
          k.require("M");
          result = multiply(a, b, width, f, width < n);
        } else {
          result = k.has("B") ? BitManipulation.apply(w, a, b, n, width, immediate) : null;
          if (result == null) {
            if (n != 128 || (width != 64 && !(op == 19 && (f == 1 || f == 5)))) return false;
            int top = immediate ? w >>> 20 & -width : h << 5;
            int shift = (immediate ? w >>> 20 : b.intValue()) & (width - 1);
            result =
                switch (f) {
                  case 0 ->
                      immediate
                          ? a.add(valueOf(w >> 20))
                          : switch (top) {
                            case 0 -> a.add(b);
                            case 1024 -> a.subtract(b);
                            default -> throw illegal();
                          };
                  case 1 -> {
                    if (top != 0) throw illegal();
                    yield a.shiftLeft(shift);
                  }
                  case 5 ->
                      switch (top) {
                        case 0 -> a.and(mask(width)).shiftRight(shift);
                        case 1024 -> signed(a, width).shiftRight(shift);
                        default -> throw illegal();
                      };
                  default -> throw illegal();
                };
          }
        }
        boolean unsignedWord =
            op == 27 && f == 1 && (w >>> 20 & -n) == 128 || op == 59 && (h == 4 || h == 16);
        k.set(d, unsignedWord ? result : signed(result, width));
      }
      default -> {
        return false;
      }
    }
    return true;
  }

  private static BigInteger multiply(BigInteger a, BigInteger b, int n, int f, boolean narrow) {
    if (narrow && f > 0 && f < 4) throw illegal();
    a = a.and(mask(n));
    b = b.and(mask(n));
    var x = signed(a, n);
    var y = signed(b, n);
    return switch (f) {
      case 0 -> a.multiply(b);
      case 1 -> x.multiply(y).shiftRight(n);
      case 2 -> x.multiply(b).shiftRight(n);
      case 3 -> a.multiply(b).shiftRight(n);
      case 4 -> y.signum() == 0 ? ONE.negate() : x.divide(y);
      case 5 -> b.signum() == 0 ? mask(n) : a.divide(b);
      case 6 -> y.signum() == 0 ? x : x.remainder(y);
      default -> b.signum() == 0 ? a : a.remainder(b);
    };
  }

  private static void atomic(Kernel<?> k, int w, BigInteger addr, BigInteger b, int d, int f) {
    k.require("A");
    int bytes = 1 << f, n = 8 * bytes, fn = w >>> 27;
    if (f < 2 || n > k.xlen() || (addr.intValue() & (bytes - 1)) != 0) throw illegal();
    var old = k.load(addr, bytes);
    var x = signed(old, n);
    var y = signed(b, n);
    b = b.and(mask(n));
    if (fn == 2) {
      if ((w >>> 20 & 31) != 0) throw illegal();
      k.reserve(addr, bytes);
    } else if (fn == 3) {
      boolean ok = k.consume(addr, bytes);
      if (ok) k.store(addr, bytes, b);
      k.set(d, ok ? ZERO : ONE);
      return;
    } else {
      var next =
          switch (fn) {
            case 0 -> old.add(b);
            case 1 -> b;
            case 4 -> old.xor(b);
            case 8 -> old.or(b);
            case 12 -> old.and(b);
            case 16 -> x.min(y);
            case 20 -> x.max(y);
            case 24 -> old.min(b);
            case 28 -> old.max(b);
            default -> throw illegal();
          };
      k.store(addr, bytes, next);
    }
    k.set(d, x);
  }
}
