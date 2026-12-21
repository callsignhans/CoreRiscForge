package coreforge;

import static coreforge.IntegerExtensionTest.*;
import static java.math.BigInteger.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

class FloatingPointTest {
  final Kernel64 k = new Kernel64("FD");

  static int fp(int fn, int s, int mode) {
    return imm(83, fn << 7 | 32 | s, mode);
  }

  void input(double a, double b) {
    k.fp.regs[1] = Double.doubleToRawLongBits(a);
    k.fp.regs[2] = Double.doubleToRawLongBits(b);
  }

  double result(int w) {
    execute(k, w);
    return Double.longBitsToDouble(k.floating(3));
  }

  @ParameterizedTest
  @CsvSource({"0,0,6", "1,0,2", "2,0,8", "3,0,2", "4,0,4", "4,1,-4", "4,2,4", "5,0,2", "5,1,4"})
  void arithmetic(int fn, int f, double answer) {
    input(4, 2);
    assertEquals(answer, result(fp(fn, 2, f)));
    assertEquals(0, k.fcsr());
  }

  @ParameterizedTest
  @CsvSource({"67,9", "71,7", "75,-7", "79,-9"})
  void fused(int op, double answer) {
    input(4, 2);
    k.fp.regs[4] = Double.doubleToLongBits(1);
    assertEquals(answer, result(op(op, 17, 0)));
    input(1, 1);
    result(op(op, 17, 2));
    if (op == 71 || op == 75) assertEquals(-0.0, Double.longBitsToDouble(k.floating(3)));
  }

  @Test
  void comparisonAndClasses() {
    input(1, 2);
    for (int f = 0; f <= 2; f++) assertEquals(f == 2 ? ZERO : ONE, execute(k, fp(20, 2, f)));
    long[] values = {
      0xfff0000000000000L,
      0xbff0000000000000L,
      Long.MIN_VALUE + 1,
      Long.MIN_VALUE,
      0,
      1,
      0x3ff0000000000000L,
      0x7ff0000000000000L,
      0x7ff0000000000001L,
      0x7ff8000000000000L
    };
    for (int i = 0; i < values.length; i++) {
      k.fp.regs[1] = values[i];
      assertEquals(ONE.shiftLeft(i), execute(k, fp(28, 0, 1)));
    }
    assertEquals(2, result(fp(5, 2, 0)));
    assertEquals(ZERO, execute(k, fp(20, 2, 1)));
    assertEquals(16, k.fcsr());
    k.fp.regs[1] = values[8];
    assertEquals(2, result(fp(5, 2, 1)));
    input(1, Double.NaN);
    assertEquals(1, result(fp(5, 2, 0)));
    assertTrue(Double.isNaN(result(fp(0, 2, 0))));
  }

  @Test
  void exceptional() {
    input(4, 0);
    assertEquals(2, result(fp(11, 0, 0)));
    assertEquals(Double.POSITIVE_INFINITY, result(fp(3, 2, 0)));
    assertEquals(8, k.fcsr());
    input(-1, 0);
    assertTrue(Double.isNaN(result(fp(11, 0, 0))));
    assertEquals(24, k.fcsr());
    input(Double.MAX_VALUE, 2);
    assertEquals(Double.MAX_VALUE, result(fp(2, 2, 1)));
    assertEquals(29, k.fcsr());
    input(Double.MIN_VALUE, 2);
    assertEquals(0, result(fp(3, 2, 0)));
    assertEquals(31, k.fcsr());
    input(1, -1);
    assertEquals(-0.0, result(fp(0, 2, 2)));
    input(1, 1);
    assertEquals(0.0, result(fp(1, 2, 0)));
    input(1, 0);
    assertEquals(0.0, result(fp(2, 2, 0)));
    input(1, 10);
    assertEquals(Math.nextDown(.1), result(fp(3, 2, 1)));
    input(1, Math.scalb(1.0, -53));
    assertEquals(Math.nextUp(1.0), result(fp(0, 2, 4)));
    input(Double.MAX_VALUE, Double.MIN_VALUE);
    assertEquals(Double.POSITIVE_INFINITY, result(fp(0, 2, 3)));
  }

  @Test
  void csrAndConversion() {
    input(2.5, 0);
    for (int m = 0; m < 5; m++) assertEquals(valueOf(m >= 3 ? 3 : 2), execute(k, fp(24, 0, m)));
    assertEquals(ONE, execute(k, imm(115, 1, 7)));
    assertEquals(ZERO, execute(k, imm(115, 2, 5)));
    k.set(1, valueOf(64));
    assertEquals(valueOf(32), execute(k, imm(115, 3, 2)));
    assertEquals(valueOf(3), execute(k, fp(24, 0, 7)));
    k.set(1, ZERO);
    execute(k, imm(115, 3, 1));
    assertEquals(0, k.fcsr());
    input(Double.NaN, 0);
    assertEquals(valueOf(Integer.MAX_VALUE), execute(k, fp(24, 0, 0)));
    input(1e20, 0);
    assertEquals(valueOf(Integer.MAX_VALUE), execute(k, fp(24, 0, 0)));
    input(-3, 0);
    assertEquals(ZERO, execute(k, fp(24, 1, 0)));
    assertEquals(16, k.fcsr());
    k.set(1, k.limit);
    assertEquals(4294967295.0, result(fp(26, 1, 0)));
    input(1.25, 0);
    execute(k, imm(83, 1025, 0));
    assertEquals(0xffffffff3fa00000L, k.floating(3));
    k.fp.regs[1] = 0x7ff0000000000001L;
    execute(k, imm(83, 1025, 0));
    assertEquals(0xffffffff7fc00000L, k.floating(3));
  }

  @Test
  void transfers() {
    k.set(1, valueOf(256));
    input(1, 2);
    for (int width = 2; width <= 3; width++) {
      execute(k, op(39, 0, width));
      execute(k, imm(7, 3, width));
      assertEquals(width == 3 ? k.floating(2) : 0xffffffff00000000L, k.floating(3));
    }
    execute(k, fp(30, 0, 0));
    assertEquals(256, k.floating(3));
    assertEquals(valueOf(k.floating(1)), execute(k, fp(28, 0, 0)));
    execute(k, imm(83, 30 << 7, 0));
    assertEquals(0xffffffff00000100L, k.floating(3));
    assertEquals(ZERO, execute(k, imm(83, 28 << 7, 0)));
  }

  @Test
  void reserved() {
    for (int w :
        new int[] {
          imm(115, 4, 1),
          imm(115, 1, 4),
          fp(4, 2, 3),
          fp(20, 2, 3),
          fp(5, 2, 3),
          fp(11, 2, 0),
          fp(0, 2, 5),
          fp(8, 1, 0),
          fp(24, 4, 0),
          fp(28, 1, 0),
          fp(30, 1, 0),
          fp(6, 0, 0),
          7,
          op(83, 2, 0)
        }) reject(k, w);
    reject(new Kernel32("F"), fp(0, 2, 0));
  }

  @Test
  void specialsAndRounding() {
    double nan = Double.NaN,
        inf = Double.POSITIVE_INFINITY,
        snan = Double.longBitsToDouble(0x7ff0000000000001L);
    for (double a : new double[] {0, 1, -1, inf, -inf, nan, snan, Double.MIN_VALUE}) {
      for (double b : new double[] {0, 1, inf, nan, snan}) {
        input(a, b);
        assertEquals(a / b, result(fp(3, 2, 0)));
        for (int f = 0; f < 3; f++)
          assertEquals(
              (f == 0 ? a <= b : f == 1 ? a < b : a == b) ? ONE : ZERO, execute(k, fp(20, 2, f)));
        for (double c : new double[] {0, 1, nan, inf, snan}) {
          k.fp.regs[4] = Double.doubleToRawLongBits(c);
          assertEquals(Math.fma(a, b, c), result(op(67, 17, 0)));
        }
      }
      input(a, 0);
      execute(k, imm(83, 1025, 0));
      assertEquals(Float.floatToIntBits((float) a), (int) k.floating(3));
      execute(k, fp(24, 0, 0));
    }
    for (double a : new double[] {-1, 1}) {
      input(a, 3);
      for (int m = 0; m < 5; m++) result(fp(3, 2, m));
      input(a, -a);
      assertEquals(0.0, result(fp(0, 2, 0)));
    }
    input(0, 0);
    assertEquals(0.0, result(fp(0, 2, 2)));
    input(0, -0.0);
    assertEquals(0.0, result(fp(1, 2, 2)));
    input(Double.MAX_VALUE, 2);
    assertEquals(Double.POSITIVE_INFINITY, result(fp(2, 2, 0)));
    input(Double.MAX_VALUE, Math.scalb(1.0, 970));
    assertEquals(Double.MAX_VALUE, result(fp(0, 2, 1)));
    input(Double.MAX_VALUE, 1);
    assertEquals(Double.MAX_VALUE, result(fp(0, 2, 4)));
    input(1, Math.scalb(1.0, -54));
    assertEquals(1, result(fp(0, 2, 4)));
    for (double a : new double[] {0.1, Double.MIN_VALUE, 1e100, 1e-40}) {
      input(a, 0);
      for (int m = 0; m < 5; m++) execute(k, imm(83, 1025, m));
    }
    for (int w : new int[] {fp(28, 0, 2), fp(30, 0, 1), fp(24, 7, 0)}) reject(k, w);
    var small = new Kernel32("FD");
    reject(small, fp(28, 0, 0));
    reject(small, fp(30, 0, 0));
  }
}
