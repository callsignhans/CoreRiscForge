package coreforge;

import static coreforge.WideRegister.*;
import static java.math.BigInteger.*;

import java.math.BigInteger;

/** B extension (Zba, Zbb, Zbs). Returns null for encodings belonging to other packs. */
final class BitManipulation {
  private BitManipulation() {}

  static BigInteger apply(int w, BigInteger a, BigInteger b, int n, int width, boolean imm) {
    int f = w >>> 12 & 7, h = w >>> 25, i = w >>> 20;
    boolean word = width == 32 && n > 32;
    if (width != n && !word) return null;
    int sh = (imm ? i : b.intValue()) & (width - 1);
    if (word && imm && f == 1 && (i & -n) == 128) return a.and(mask(32)).shiftLeft(i & (n - 1));
    if (imm) {
      if (f == 1) {
        switch (i) {
          case 1536:
            return valueOf(width - a.and(mask(width)).bitLength());
          case 1537:
            int low = a.and(mask(width)).getLowestSetBit();
            return valueOf(low < 0 ? width : low);
          case 1538:
            return valueOf(a.and(mask(width)).bitCount());
        }
        if (!word && i == 1540) return signed(a, 8);
        if (!word && i == 1541) return signed(a, 16);
      }
      if (f == 5 && (i & -width) == 1536) return rotate(a, width, sh);
      if (word) return null;
      if (f == 5 && i == 0x287) {
        BigInteger out = ZERO;
        for (int j = 0; j < n; j += 8)
          if (a.shiftRight(j).byteValue() != 0) out = out.or(valueOf(255).shiftLeft(j));
        return out;
      }
      if (f == 5 && i == 0x680 + n - 8) {
        byte[] reversed = new byte[n / 8];
        for (int j = 0; j < reversed.length; j++) reversed[j] = a.shiftRight(j * 8).byteValue();
        return new BigInteger(1, reversed);
      }
      h = (i & -n) >>> 5;
    } else {
      if (h == 48 && (f == 1 || f == 5)) return rotate(a, width, f == 1 ? width - sh : sh);
      if (h == 4 && f == 4 && (w >>> 20 & 31) == 0 && (word || n == 32)) return a.and(mask(16));
      if (h == 16 && (f == 2 || f == 4 || f == 6))
        return (word ? a.and(mask(32)) : a).shiftLeft(f / 2).add(b);
      if (word) return h == 4 && f == 0 ? a.and(mask(32)).add(b) : null;
      if (h == 32) {
        switch (f) {
          case 4:
            return a.xor(b).not();
          case 6:
            return a.or(b.not());
          case 7:
            return a.andNot(b);
        }
      }
      if (h == 5) {
        var x = signed(a, n);
        var y = signed(b, n);
        return switch (f) {
          case 4 -> x.min(y);
          case 5 -> a.min(b);
          case 6 -> x.max(y);
          case 7 -> a.max(b);
          default -> null;
        };
      }
    }
    if (f == 5 && h == 36) return a.testBit(sh) ? ONE : ZERO;
    if (f != 1) return null;
    return switch (h) {
      case 20 -> a.setBit(sh);
      case 36 -> a.clearBit(sh);
      case 52 -> a.flipBit(sh);
      default -> null;
    };
  }

  private static BigInteger rotate(BigInteger a, int n, int sh) {
    a = a.and(mask(n));
    return a.shiftRight(sh).or(a.shiftLeft(n - sh));
  }
}
