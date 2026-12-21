package coreforge;

import static java.math.BigInteger.*;
import static org.junit.jupiter.api.Assertions.*;

import java.math.BigInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

class IntegerExtensionTest {
  static int op(int code, int high, int f) {
    return high << 25 | 2 << 20 | 1 << 15 | f << 12 | 3 << 7 | code;
  }

  static int imm(int code, int i, int f) {
    return i << 20 | 1 << 15 | f << 12 | 3 << 7 | code;
  }

  static BigInteger execute(Kernel<?> k, int word) {
    k.store(ZERO, 4, valueOf(word));
    k.set(32, ZERO);
    k.step();
    return k.x(3);
  }

  static void reject(Kernel<?> k, int word) {
    var before = k.retired();
    assertThrows(IllegalArgumentException.class, () -> execute(k, word), Integer.toHexString(word));
    assertEquals(ZERO, k.x(32));
    assertEquals(before, k.retired());
  }

  @ParameterizedTest
  @ValueSource(ints = {32, 64, 128})
  void multiplicationAndDivision(int n) {
    var k = Kernel.create(n, "M");
    k.set(1, valueOf(-7));
    k.set(2, valueOf(3));
    var expected =
        new BigInteger[] {
          valueOf(-21),
          valueOf(-1),
          valueOf(-1),
          TWO,
          valueOf(-2),
          k.x(1).divide(valueOf(3)),
          valueOf(-1),
          k.x(1).mod(valueOf(3))
        };
    for (int f = 0; f < 8; f++) assertEquals(expected[f].and(k.limit), execute(k, op(51, 1, f)));
    k.set(2, ZERO);
    for (int f = 4; f <= 7; f++) assertEquals(f < 6 ? k.limit : k.x(1), execute(k, op(51, 1, f)));
    k.set(1, ONE.shiftLeft(n - 1));
    k.set(2, k.limit);
    assertEquals(k.x(1), execute(k, op(51, 1, 4)));
    if (n > 32) {
      reject(k, op(59, 1, 2));
      assertEquals(ZERO, execute(k, op(59, 1, 0)));
    }
  }

  @ParameterizedTest
  @CsvSource({"0,1", "1,3", "4,-3", "8,-1", "12,2", "16,-2", "20,3", "24,3", "28,-2"})
  void atomics(int fn, long expected) {
    var k = new Kernel64("A");
    var a = valueOf(256);
    k.set(1, a);
    k.set(2, valueOf(3));
    k.store(a, 4, valueOf(-2));
    assertEquals(k.limit.subtract(ONE), execute(k, op(47, fn << 2 | 3, 2)));
    assertEquals(valueOf(expected).and(WideRegister.mask(32)), k.load(a, 4));
  }

  @Test
  void reservations() {
    var k = new Kernel128("A");
    k.set(1, valueOf(256));
    k.set(2, ONE.shiftLeft(100));
    int lr = imm(47, 256, 4), sc = op(47, 12, 4);
    k.store(ZERO, 4, valueOf(lr));
    k.store(valueOf(4), 4, valueOf(sc));
    k.store(valueOf(8), 4, valueOf(sc));
    k.step();
    k.step();
    assertEquals(ZERO, k.x(3));
    assertEquals(k.x(2), k.load(k.x(1), 16));
    k.step();
    assertEquals(ONE, k.x(3));
    k.set(32, ZERO);
    k.step();
    k.store(k.x(1), 1, ONE);
    k.step();
    assertEquals(ONE, k.x(3));
    reject(k, op(47, 8, 2));
    reject(k, op(47, 20, 2));
    k.set(1, ONE);
    reject(k, lr);
  }

  @ParameterizedTest
  @CsvSource({
    "51,16,2,12,26",
    "51,16,4,12,50",
    "51,16,6,12,98",
    "59,16,2,-1,8589934592",
    "59,4,0,-1,4294967297",
    "51,32,4,3,-2",
    "51,32,6,3,-1",
    "51,32,7,3,1",
    "51,5,4,-1,-1",
    "51,5,5,-1,2",
    "51,5,6,-1,2",
    "51,5,7,-1,-1",
    "51,48,1,3,12",
    "51,48,5,8,2",
    "51,20,1,0,4",
    "51,36,1,7,3",
    "51,52,1,7,3",
    "51,36,5,4,1",
    "19,1536,1,1,63",
    "19,1537,1,8,3",
    "19,1538,1,7,3",
    "19,1540,1,255,-1",
    "19,1541,1,65535,-1",
    "19,1540,5,16,1",
    "19,647,5,256,65280",
    "19,1720,5,1,72057594037927936",
    "27,129,1,-1,8589934590",
    "27,1536,1,1,31",
    "27,1537,1,0,32",
    "27,1538,1,-1,32",
    "27,1537,5,1,-2147483648",
    "19,641,1,0,2",
    "19,1153,1,3,1",
    "19,1665,1,3,1",
    "19,1153,5,3,1",
    "59,48,1,1,4",
    "59,48,5,8,2",
    "59,0,0,7,9",
    "27,1,0,1,2"
  })
  void bitOperations(int code, int selector, int f, long input, long expected) {
    var k = new Kernel64("B");
    k.set(1, valueOf(input));
    k.set(2, TWO);
    int w = code == 19 || code == 27 ? imm(code, selector, f) : op(code, selector, f);
    assertEquals(valueOf(expected).and(k.limit), execute(k, w));
  }

  @Test
  void draft128() {
    var k = new Kernel128("MB");
    var a = ONE.shiftLeft(99);
    var data = k.limit.subtract(ONE);
    k.set(1, a);
    k.set(2, data);
    execute(k, op(35, 0, 4) & ~(31 << 7));
    assertEquals(data, execute(k, imm(15, 0, 2)));
    assertEquals(data, execute(k, imm(3, 0, 3)));
    assertEquals(WideRegister.mask(64).subtract(ONE), execute(k, imm(3, 0, 7)));
    assertEquals(data, execute(k, imm(3, 0, 2)));
    k.set(1, ONE);
    k.set(2, TWO);
    assertEquals(a, execute(k, imm(19, 99, 1)));
    assertEquals(valueOf(3), execute(k, op(123, 0, 0)));
    assertEquals(k.limit, execute(k, op(123, 32, 0)));
    assertEquals(valueOf(4), execute(k, op(123, 0, 1)));
    assertEquals(valueOf(6), execute(k, imm(91, 5, 0)));
    assertEquals(TWO, execute(k, op(123, 1, 0)));
    k.set(1, k.limit);
    assertEquals(k.limit, execute(k, imm(91, 1025, 5)));
    assertEquals(ONE, execute(k, imm(19, 127, 5)));
    assertEquals(valueOf(65535), execute(k, imm(59, 128, 4)));
    reject(k, op(123, 3, 0));
    reject(k, op(123, 3, 1));
    reject(k, op(123, 3, 5));
    reject(k, op(123, 0, 6));
  }

  @Test
  void realWideRegisters() {
    var k = new Kernel64();
    var r = new Register64(-8);
    var t = new Register64(2);
    assertEquals(valueOf(-6), r.add(t).value);
    assertEquals(valueOf(-10), r.subtract(t).value);
    assertEquals(valueOf(-16), r.multiply(t).value);
    assertEquals(valueOf(-4), r.divide(t).value);
    assertEquals(ZERO, r.modulus(t).value);
    assertEquals(valueOf(8), r.negate().value);
    assertEquals(valueOf(7), r.not().value);
    assertEquals(ZERO, r.and(t).value);
    assertEquals(valueOf(-6), r.or(t).value);
    assertEquals(valueOf(-6), r.xor(t).value);
    assertEquals(1, r.getHightBit());
    assertEquals(-1, r.compareZero());
    assertTrue(r.compareTo(t) < 0);
    assertEquals(valueOf(-32), r.shiftLeft(t).value);
    assertEquals(valueOf(-2), r.shiftRight(t).value);
    assertEquals(valueOf(Long.MAX_VALUE / 2 - 1), r.shiftRightUnsigned(t).value);
    k.set(1, ONE);
    k.set(2, valueOf(40));
    assertEquals(ONE.shiftLeft(40), execute(k, op(51, 0, 1)));
    assertEquals(valueOf(-4096).and(k.limit), execute(k, 0xfffff197));
    var wide = new Kernel128();
    var v = new Register128(-1);
    wide.writeRamBits(v.createFromUnsignImmutable(5), v, (byte) 128);
    assertEquals(v.value, wide.readRamBits(new Register128(5), (byte) 128).value);
    assertEquals(-1, new Register32(-1).compareZero());
  }

  @Test
  void traps() {
    var k = new Kernel32();
    assertEquals(32, k.getNumberPC());
    assertEquals(4, new Rv64Fixtures.FakeKernel64().alignment());
    assertEquals(4, new Rv64Fixtures.FakeKernel64().instructionSize());
    assertThrows(IllegalArgumentException.class, () -> Kernel.create(16, ""));
    assertThrows(IllegalArgumentException.class, () -> k.load(ZERO, 17));
    assertThrows(IllegalArgumentException.class, () -> k.store(ZERO, 0, ZERO));
    reject(k, 0x163);
    reject(k, 0x2000e7);
    reject(k, 0x3b);
    reject(k, 0x7b);
    for (int w : new int[] {op(51, 1, 0), op(47, 0, 2), 0x53, 0x0001, op(51, 5, 7)}) reject(k, w);
    var shift = new coreforge.commands.RV32I.SriCommand<>(k);
    shift.setValue(new int[] {1, 2, 64});
    assertThrows(IllegalArgumentException.class, shift::startAction);
    reject(new Kernel64("B"), op(51, 5, 2));
    assertEquals(ZERO, execute(k, 0x100f));
  }

  @ParameterizedTest
  @ValueSource(ints = {32, 64, 128})
  void compressedEncodingSpace(int width) {
    int valid = 0;
    for (int c = 0; c <= 65535; c++)
      if ((c & 3) != 3) {
        int w;
        try {
          w = Compressed.expand(c, width);
        } catch (IllegalArgumentException reserved) {
          continue;
        }
        assertEquals(3, w & 3);
        valid++;
      }
    assertTrue(valid > 40000 && valid < 49152);
    var k = Kernel.create(width, "C");
    assertEquals(ZERO, execute(k, 0x4181));
    assertEquals(TWO, k.x(32));
    k.set(8, ONE);
    execute(k, 0x0405);
    assertEquals(TWO, k.x(8));
    k.set(8, valueOf(10));
    execute(k, 0x9402);
    assertEquals(TWO, k.x(1));
    assertEquals(valueOf(10), k.x(32));
    reject(k, 0);
  }

  @Test
  void boundaryCases() {
    var k = new Kernel128("MAB");
    for (int a : new int[] {-2, -1, 0, 1})
      for (int b : new int[] {-2, -1, 0, 1}) {
        k.set(1, valueOf(a));
        k.set(2, valueOf(b));
        boolean less = Integer.compareUnsigned(a, b) < 0;
        assertEquals(less ? ONE : ZERO, execute(k, op(51, 0, 3)));
        assertEquals(less ? ONE : ZERO, execute(k, imm(19, b, 3)));
        for (int f : new int[] {6, 7}) {
          execute(k, op(99, 0, f) & ~(31 << 7));
          assertEquals(less == (f == 6) ? ZERO : valueOf(4), k.x(32));
        }
      }
    for (int f : new int[] {0, 1, 5}) {
      assertEquals(TWO, execute(k, op(59, 0, f)).add(f == 5 ? TWO : ZERO));
      execute(k, imm(27, 1, f));
      execute(k, op(59, 32, f == 1 ? 0 : f));
    }
    assertEquals(ONE, execute(k, op(59, 1, 4)));
    assertEquals(ZERO, execute(k, op(51, 36, 5)));
    assertEquals(ONE, execute(k, imm(19, 1540, 1)));
    assertEquals(ONE, execute(k, imm(19, 1541, 1)));
    for (int w :
        new int[] {
          op(51, 48, 2),
          op(51, 4, 4),
          imm(51, 128, 4),
          op(51, 16, 0),
          op(59, 4, 1),
          op(51, 32, 1),
          op(47, 0, 1),
          op(47, 0, 5),
          imm(15, 0, 3),
          imm(3, 0, 4) & ~127 | 35 | 1 << 12
        }) reject(k, w);
    assertEquals(ZERO, execute(new Kernel32("B"), imm(51, 128, 4)));
    k.set(1, valueOf(64));
    execute(k, op(35, 0, 0));
    assertEquals(ONE, k.load(valueOf(67), 1));
    assertEquals(ZERO, execute(k, imm(3, 0, 0)));
    k.reserve(ZERO, 4);
    assertFalse(k.consume(ZERO, 8));
    assertFalse(new Register32(0).isGreaterRegisterhanOrEqual(new Register32(1)));
    assertThrows(IllegalArgumentException.class, () -> new Kernel64("Z"));
    assertThrows(IllegalArgumentException.class, () -> k.load(ZERO, 0));
    assertThrows(IllegalArgumentException.class, () -> k.load(ONE.negate(), 1));
    assertThrows(IllegalArgumentException.class, () -> k.store(ZERO, 17, ZERO));
    class Format extends coreforge.typesFormat.ImmediateTypeFormat<Register32> {
      Format() {
        super(19, new Kernel32(), java.util.List.of());
      }

      void boundaries() {
        assertEquals(0, getNbits(5, 0));
        assertEquals(5, getNbits(5, 32));
      }
    }
    new Format().boundaries();
  }
}
