package coreforge;

import static coreforge.WideRegister.*;
import static java.math.BigInteger.*;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** A single hart. Debugger addresses and integer snapshots are unsigned, including RV128. */
public abstract class Kernel<T extends Register<T>> implements KernelCommand<T>, KernelDebug {
  final String extensions;
  final BigInteger limit;
  private final int width;
  private final Function<BigInteger, T> make;
  private final Function<T, BigInteger> bits;
  private final List<T> regs;
  private final Map<BigInteger, byte[]> pages = new HashMap<>();
  /** Optional memory-mapped I/O handler attached outside guest RAM. */
  public interface Mmio {
    boolean handles(long address);

    long read(long address, int bytes);

    void write(long address, int bytes, long value);
  }

  private final Decoder<T> decoder;
  private Mmio mmio;
  private int size = 4;
  private boolean jumped;
  private BigInteger reservation;
  private int reservedSize;
  final FloatingPoint fp = new FloatingPoint();
  private String stop = "";
  private long retired;

  Kernel(int width, String extensions, Function<BigInteger, T> make, Function<T, BigInteger> bits) {
    if (!extensions.matches("[MAFDBC]*") || extensions.contains("D") && !extensions.contains("F"))
      throw new IllegalArgumentException("Expected MAFDBC subset. D requires F.");
    this.width = width;
    this.extensions = extensions;
    this.make = make;
    this.bits = bits;
    limit = mask(width);
    regs = new ArrayList<>(Collections.nCopies(REGISTER_COUNT, make.apply(ZERO)));
    decoder = new Decoder<>(this, width == 32 ? List.of("RV32I") : List.of("RV32I", "RV64I"));
  }

  /** Construct a fresh CPU. I is implicit. */
  public static Kernel<?> create(int width, String extensions) {
    return switch (width) {
      case 32 -> new Kernel32(extensions);
      case 64 -> new Kernel64(extensions);
      case 128 -> new Kernel128(extensions);
      default -> throw new IllegalArgumentException("Expected RV32, RV64 or RV128");
    };
  }

  public String extensions() {
    return extensions;
  }

  public int xlen() {
    return width;
  }

  /** Returns the register slot index holding the program counter. */
  public int getNumberPC() {
    return REGISTER_COUNT - 1;
  }

  /**
   * Captures all 33 register slots (x0–x31 and pc). For RV128, each value holds the low 64 bits;
   * use {@link #x(int)} for the full 128-bit unsigned value.
   */
  @Override
  public List<RegisterValue> dumpRegisters() {
    List<RegisterValue> values = new ArrayList<>(REGISTER_COUNT);
    for (int index = 0; index < REGISTER_COUNT; index++) {
      values.add(new RegisterValue(index, x(index).longValue()));
    }
    return List.copyOf(values);
  }

  /**
   * Reads consecutive cells of the requested width. For RV64 and RV128, negative {@code long}
   * addresses are interpreted as unsigned 64-bit addresses.
   */
  @Override
  public Stream<MemoryCell> dumpMemory(long startAddress, int count, DumpWidth width) {
    int cellSize = width.bytes();
    if (count < 0) {
      throw new IllegalArgumentException("Dump count must not be negative");
    }
    if (this.width == 32 && startAddress < 0) {
      throw new IllegalArgumentException("Dump exceeds the RV32 address range");
    }
    BigInteger start =
        startAddress < 0 ? valueOf(startAddress).add(ONE.shiftLeft(64)) : valueOf(startAddress);
    BigInteger byteCount = valueOf((long) count * cellSize);
    if (start.add(byteCount).compareTo(limit.add(ONE)) > 0) {
      throw new IllegalArgumentException("Dump exceeds the RV" + this.width + " address range");
    }
    return IntStream.range(0, count)
        .mapToObj(
            index -> {
              BigInteger address = start.add(valueOf((long) index * cellSize));
              return new MemoryCell(address.longValue(), load(address, cellSize).longValue());
            });
  }

  public int alignment() {
    return has("C") ? 2 : 4;
  }

  public int instructionSize() {
    return size;
  }

  boolean has(String name) {
    return extensions.contains(name);
  }

  void require(String name) {
    if (!has(name)) throw new IllegalArgumentException("Disabled extension " + name);
  }

  public T readReg(int i) {
    return regs.get(i);
  }

  public void writeReg(int i, T r) {
    if (i != 0) regs.set(i, r);
    if (i == 32) jumped = true;
  }

  private BigInteger address(Register<T> r) {
    return bits.apply(r.getVal()).and(limit);
  }

  /** Integer register or PC (index 32), as an unsigned bit pattern. */
  public BigInteger x(int i) {
    return address(readReg(i));
  }

  /** Write low XLEN bits. Register zero ignores writes. */
  public void set(int i, BigInteger v) {
    writeReg(i, make.apply(v));
  }

  /** Raw floating-point register, including NaN boxing. */
  public long floating(int i) {
    return fp.regs[i];
  }

  public int fcsr() {
    return fp.csr;
  }

  public String stopReason() {
    return stop;
  }

  public long retired() {
    return retired;
  }

  public void setMmio(Mmio mmio) {
    this.mmio = mmio;
  }

  void check(BigInteger a, int bytes) {
    if (a.signum() < 0 || a.add(valueOf(bytes - 1)).compareTo(limit) > 0)
      throw new IllegalArgumentException("Address outside RV" + width);
  }

  /** Load 1 to 16 little-endian bytes. */
  public BigInteger load(BigInteger a, int bytes) {
    if (bytes < 1 || bytes > 16) throw new IllegalArgumentException("Bad transfer size");
    check(a, bytes);
    if (mmio != null && a.bitLength() <= 64 && mmio.handles(a.longValue()))
      return valueOf(mmio.read(a.longValue(), bytes)).and(mask(bytes * 8));
    byte[] data = new byte[bytes];
    for (int i = bytes - 1; i >= 0; i--, a = a.add(ONE)) {
      byte[] page = pages.get(a.shiftRight(12));
      if (page != null) data[i] = page[a.intValue() & 4095];
    }
    return new BigInteger(1, data);
  }

  /** Store low bytes after validating the entire address range. */
  public void store(BigInteger a, int bytes, BigInteger v) {
    if (bytes < 1 || bytes > 16) throw new IllegalArgumentException("Bad transfer size");
    check(a, bytes);
    reservation = null;
    if (mmio != null && a.bitLength() <= 64 && mmio.handles(a.longValue())) {
      mmio.write(a.longValue(), bytes, v.longValue());
      return;
    }
    for (int i = 0; i < bytes; i++, a = a.add(ONE), v = v.shiftRight(8)) {
      pages.computeIfAbsent(a.shiftRight(12), k -> new byte[4096])[a.intValue() & 4095] =
          v.byteValue();
    }
  }

  // Pages stay attached for the lifetime of this hart. Batch execution caches their identities.
  byte[] page(BigInteger index) {
    return pages.computeIfAbsent(index, ignored -> new byte[4096]);
  }

  void finishBatch(long[] registers, long pc, int count) {
    for (int i = 1; i < 32; i++) set(i, valueOf(registers[i]));
    set(32, valueOf(pc));
    size = 4;
    retired += count;
  }

  void invalidateReservation() {
    reservation = null;
  }

  void reserve(BigInteger a, int bytes) {
    reservation = a;
    reservedSize = bytes;
  }

  boolean consume(BigInteger a, int bytes) {
    boolean ok = a.equals(reservation) && reservedSize == bytes;
    reservation = null;
    return ok;
  }

  private int count(byte n) {
    int b = Byte.toUnsignedInt(n);
    if (b == 0 || b > width) throw new IllegalArgumentException("Invalid register width");
    return b;
  }

  public T readRamBits(Register<T> a, byte n) {
    int b = count(n);
    return make.apply(load(address(a), (b + 7) / 8).and(mask(b)));
  }

  public void writeRamBits(Register<T> a, T v, byte n) {
    int b = count(n), bytes = (b + 7) / 8;
    var value = address(v).and(mask(b));
    if (b % 8 != 0) value = value.or(load(address(a), bytes).andNot(mask(b)));
    store(address(a), bytes, value);
  }

  public byte readRamByte(Register<T> a) {
    return load(address(a), 1).byteValue();
  }

  public void writeRamByte(Register<T> a, byte v) {
    store(address(a), 1, valueOf(v));
  }

  public short readRamShort(Register<T> a) {
    return load(address(a), 2).shortValue();
  }

  public void writeRamShort(Register<T> a, short v) {
    store(address(a), 2, valueOf(v));
  }

  public int readRamInt(Register<T> a) {
    return load(address(a), 4).intValue();
  }

  public void writeRamInt(Register<T> a, int v) {
    store(address(a), 4, valueOf(v));
  }

  public long readRamLong(Register<T> a) {
    return load(address(a), 8).longValue();
  }

  public void writeRamLong(Register<T> a, long v) {
    store(address(a), 8, valueOf(v));
  }

  /** Execute one instruction, preserving PC on a trap. ECALL and EBREAK stop this hart. */
  public void step() {
    if (!stop.isEmpty()) return;
    var pc = x(32);
    if ((pc.intValue() & (alignment() - 1)) != 0)
      throw new IllegalArgumentException("Misaligned PC");
    int low = load(pc, 2).intValue();
    size = (low & 3) == 3 ? 4 : 2;
    if (size == 2) require("C");
    int word = size == 2 ? Compressed.expand(low, width) : load(pc, 4).intValue();
    jumped = false;
    if (!Extensions.execute(this, word)) {
      var command = decoder.parse(ByteBuffer.allocate(4).putInt(word).array());
      command.startPrecondition();
      command.startAction();
      if (word == 0x73 || word == 0x100073) stop = word == 0x73 ? "ECALL" : "EBREAK";
    }
    if (!jumped) set(32, pc.add(valueOf(size)));
    retired++;
  }
}
