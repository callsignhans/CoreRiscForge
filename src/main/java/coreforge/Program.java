package coreforge;

import static java.math.BigInteger.*;

import java.math.BigInteger;
import java.nio.*;

/** Loads flat binaries or statically linked little-endian RISC-V ELF executables into fresh RAM. */
public final class Program {
  private Program() {}

  private static BigInteger field(ByteBuffer b, int p, boolean wide) {
    return wide
        ? valueOf(b.getLong(p)).and(WideRegister.mask(64))
        : valueOf(Integer.toUnsignedLong(b.getInt(p)));
  }

  private static void copy(Kernel<?> k, BigInteger address, byte[] image, int offset, int size) {
    k.check(address, size);
    for (int i = 0; i < size; ) {
      int n = Math.min(16, size - i);
      byte[] block = new byte[n];
      for (int j = 0; j < n; j++) block[n - 1 - j] = image[offset + i + j];
      k.store(address.add(valueOf(i)), n, new BigInteger(1, block));
      i += n;
    }
  }

  /** ELF selects XLEN and entry from its header. Raw binaries start at the supplied address. */
  public static Kernel<?> load(byte[] image, int width, String extensions, BigInteger base) {
    ByteBuffer b = ByteBuffer.wrap(image).order(ByteOrder.LITTLE_ENDIAN);
    if (image.length < 2) throw new IllegalArgumentException("Program is empty or truncated");
    if (image.length < 4 || b.getInt(0) != 0x464c457f) {
      var k = Kernel.create(width, extensions);
      copy(k, base, image, 0, image.length);
      k.set(32, base);
      return k;
    }
    boolean wide = image.length > 4 && image[4] == 2;
    if (image.length < (wide ? 64 : 52)
        || !wide && image[4] != 1
        || image[5] != 1
        || image[6] != 1
        || b.getShort(16) != 2
        || b.getShort(18) != 243
        || b.getInt(20) != 1)
      throw new IllegalArgumentException("Expected little-endian RISC-V ELF32/64 EXEC");
    var k = Kernel.create(wide ? 64 : 32, extensions);
    var entry = field(b, 24, wide);
    var table = field(b, wide ? 32 : 28, wide);
    int stride = Short.toUnsignedInt(b.getShort(wide ? 54 : 42)),
        count = Short.toUnsignedInt(b.getShort(wide ? 56 : 44));
    if (stride < (wide ? 56 : 32)
        || table.add(valueOf((long) stride * count)).compareTo(valueOf(image.length)) > 0)
      throw new IllegalArgumentException("Invalid program header table");
    boolean executable = false;
    for (int i = 0; i < count; i++) {
      int p = table.intValue() + i * stride, type = b.getInt(p);
      if (type == 2 || type == 3)
        throw new IllegalArgumentException("Dynamic linking is unsupported");
      if (type != 1) continue;
      var offset = field(b, p + (wide ? 8 : 4), wide);
      var addr = field(b, p + (wide ? 16 : 8), wide);
      var size = field(b, p + (wide ? 32 : 16), wide);
      var memory = field(b, p + (wide ? 40 : 20), wide);
      if (size.compareTo(memory) > 0
          || offset.add(size).compareTo(valueOf(image.length)) > 0
          || addr.add(memory).compareTo(k.limit.add(ONE)) > 0)
        throw new IllegalArgumentException("Invalid ELF load segment");
      if ((b.getInt(p + (wide ? 4 : 24)) & 1) != 0
          && entry.compareTo(addr) >= 0
          && entry.compareTo(addr.add(size)) < 0) executable = true;
      copy(k, addr, image, offset.intValue(), size.intValue());
    }
    if (!executable) throw new IllegalArgumentException("Entry outside executable segment");
    k.set(32, entry);
    return k;
  }
}
