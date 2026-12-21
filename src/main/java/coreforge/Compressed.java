package coreforge;

import static coreforge.Extensions.illegal;

/** Expand an RVC halfword. Link addresses still use the original instruction length. */
final class Compressed {
  private Compressed() {}

  private static int i(int op, int rd, int f, int base, int imm) {
    return imm << 20 | base << 15 | f << 12 | rd << 7 | op;
  }

  private static int reg(int op, int d, int f, int a, int b, int high) {
    return i(op, d, f, a, high << 5 | b);
  }

  private static int sign(int v, int n) {
    return v << (32 - n) >> (32 - n);
  }

  static int expand(int c, int n) {
    int q = c & 3,
        f = c >>> 13,
        d = c >>> 7 & 31,
        b = c >>> 2 & 31,
        a = 8 + (d & 7),
        r = 8 + (b & 7);
    int high = c >>> 12 & 1, imm = sign(high << 5 | b, 6);
    if (q == 0 && f == 0) {
      int off = (c >>> 7 & 15) << 6 | (c >>> 11 & 3) << 4 | (c >>> 5 & 1) << 3 | (c >>> 6 & 1) << 2;
      if (off == 0) throw illegal();
      return i(19, r, 0, 2, off);
    }
    if (q == 1) {
      switch (f) {
        case 0:
          return i(19, d, 0, d, imm);
        case 1:
          if (n != 32) {
            if (d == 0) throw illegal();
            return i(27, d, 0, d, imm);
          }
          return jump(c, 1);
        case 2:
          return i(19, d, 0, 0, imm);
        case 3:
          if (imm == 0) throw illegal();
          if (d == 2) {
            int off = high << 9 | (b & 6) << 6 | (b & 16) << 2 | (b & 1) << 5 | (b & 8) << 1;
            return i(19, 2, 0, 2, sign(off, 10));
          }
          return imm << 12 | d << 7 | 55;
        case 4:
          int sub = d >>> 3;
          if (sub == 2) return i(19, a, 7, a, imm);
          if (sub != 3) {
            if (n == 32 && high != 0) throw illegal();
            int sh = n == 128 && imm == 0 ? 64 : imm & (n - 1);
            return i(19, a, 5, a, sh | sub << 10);
          }
          int kind = b >>> 3;
          if (high != 0) {
            if (n == 32 || kind > 1) throw illegal();
            return reg(59, a, 0, a, r, kind == 0 ? 32 : 0);
          }
          return reg(51, a, new int[] {0, 4, 6, 7}[kind], a, r, kind == 0 ? 32 : 0);
        case 5:
          return jump(c, 0);
        default:
          int off = sign(high << 8 | (b & 24) << 3 | (b & 1) << 5 | (d & 24) | (b & 6), 9);
          return (off >> 12 & 1) << 31
              | (off >> 5 & 63) << 25
              | a << 15
              | (f - 6) << 12
              | (off & 30) << 7
              | (off >> 11 & 1) << 7
              | 99;
      }
    }
    if (q == 2) {
      if (f == 0) {
        if (n == 32 && high != 0) throw illegal();
        return i(19, d, 1, d, n == 128 && imm == 0 ? 64 : imm & 63);
      }
      if (f == 4) {
        if (b != 0) return reg(51, d, 0, high * d, b, 0);
        if (d != 0) return i(103, high, 0, d, 0);
        if (high == 0) throw illegal();
        return 0x100073;
      }
    }
    if (f == 4) throw illegal();
    boolean store = f >= 5, stack = q == 2;
    int type = f & 3;
    boolean floating = type == 1 && n < 128 || type == 3 && n == 32;
    int width = type == 1 ? (n == 128 ? 4 : 3) : type == 3 && n != 32 ? 3 : 2;
    int base = stack ? 2 : a, data = stack ? (store ? b : d) : r;
    int offset;
    if (!stack) {
      int mid = c >>> 10 & 7;
      offset =
          switch (width) {
            case 2 -> mid << 3 | (b & 16) >> 2 | (b & 8) << 3;
            case 3 -> mid << 3 | (b & 24) << 3;
            default -> (mid & 6) << 3 | (b & 24) << 3 | (mid & 1) << 8;
          };
    } else if (store) {
      int v = c >>> 7 & 63;
      offset =
          switch (width) {
            case 2 -> (v >> 2) << 2 | (v & 3) << 6;
            case 3 -> (v >> 3) << 3 | (v & 7) << 6;
            default -> (v >> 4) << 4 | (v & 15) << 6;
          };
    } else {
      if (d == 0 && !floating) throw illegal();
      offset =
          high << 5
              | switch (width) {
                case 2 -> b & 28 | (b & 3) << 6;
                case 3 -> b & 24 | (b & 7) << 6;
                default -> b & 16 | (b & 15) << 6;
              };
    }
    if (store)
      return offset >>> 5 << 25
          | data << 20
          | base << 15
          | width << 12
          | (offset & 31) << 7
          | (floating ? 39 : 35);
    return i(width == 4 ? 15 : floating ? 7 : 3, data, width == 4 ? 2 : width, base, offset);
  }

  private static int jump(int c, int link) {
    int off =
        sign(
            (c & 4096) >> 1
                | (c & 256) << 2
                | (c & 1536) >> 1
                | (c & 64) << 1
                | (c & 128) >> 1
                | (c & 4) << 3
                | (c & 2048) >> 7
                | (c & 56) >> 2,
            12);
    return (off >> 20 & 1) << 31
        | (off & 2046) << 20
        | (off >> 11 & 1) << 20
        | off & 0xff000
        | link << 7
        | 111;
  }
}
