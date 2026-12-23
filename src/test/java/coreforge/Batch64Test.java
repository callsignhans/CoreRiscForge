package coreforge;

import static java.math.BigInteger.*;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Random;
import org.junit.jupiter.api.Test;

class Batch64Test {
  private final Kernel64 cpu = new Kernel64("M");
  private final Kernel64 reference = new Kernel64("M");
  private final Batch64 batch = new Batch64(cpu);

  private void compare(int word, long a, long b) {
    for (var k : new Kernel64[] {cpu, reference}) {
      k.set(32, ZERO);
      k.set(1, valueOf(a));
      k.set(2, valueOf(b));
      k.store(ZERO, 4, valueOf(word));
    }
    reference.step();
    new Batch64(cpu).run(1);
    assertEquals(reference.x(3), cpu.x(3), Integer.toHexString(word));
    assertEquals(reference.x(32), cpu.x(32));
    assertEquals(reference.retired(), cpu.retired());
  }

  private void loadProgram(Kernel64 k, int addr, int... words) {
    var buf = ByteBuffer.allocate(words.length * 4).order(ByteOrder.LITTLE_ENDIAN);
    for (int w : words) buf.putInt(w);
    byte[] raw = buf.array();
    for (int i = 0; i < raw.length; i++) k.store(valueOf(addr + i), 1, valueOf(raw[i] & 255));
    k.set(32, valueOf(addr));
  }

  private void runExact(Kernel64 fastCpu, Batch64 fast, Kernel64 ref, int steps) {
    fast.run(steps);
    for (int i = 0; i < steps && ref.stopReason().isEmpty(); i++) ref.step();
    for (int r = 0; r < 33; r++) assertEquals(ref.x(r), fastCpu.x(r), "reg x" + r);
    assertEquals(ref.retired(), fastCpu.retired());
  }

  @Test
  void arithmetic() {
    var random = new Random(79);
    for (int i = 0; i < 32; i++) {
      long a = random.nextLong(), b = i == 0 ? 0 : random.nextLong();
      for (int f = 0; f < 8; f++) {
        int base = 2 << 20 | 1 << 15 | f << 12 | 3 << 7;
        compare(base | 51, a, b);
        compare(base | 19, a, b);
        compare(base | 51 | 1 << 25, a, b);
        if (f == 0 || f >= 4) compare(base | 59 | 1 << 25, a, b);
        if (f == 0 || f == 1 || f == 5) {
          compare(base | 59, a, b);
          compare(base | 27, a, b);
        }
        if (f == 0 || f == 5) {
          compare(base | 51 | 1 << 30, a, b);
          compare(base | 59 | 1 << 30, a, b);
        }
      }
    }
  }

  @Test
  void transfer() {
    for (int f = 0; f < 4; f++) {
      compare(2 << 20 | 1 << 15 | f << 12 | 35, 4096, -123);
      assertEquals(reference.load(valueOf(4096), 8), cpu.load(valueOf(4096), 8));
    }
    for (int f = 0; f < 7; f++)
      compare(1 << 15 | f << 12 | 3 << 7 | 3, 4096, 0);
    compare(0x0000b183, 4095, 0);
    compare(0x0000b183, 1L << 30, 0);
    int[] pixels = new int[2];
    batch.readPixels(4096, pixels);
    assertArrayEquals(new int[] {-123, -1}, pixels);
    int[] crossPage = new int[1030];
    batch.readPixels(0, crossPage);

    // Indexed 8-bit framebuffer + palette RAMDAC read across page boundary.
    var palCpu = new Kernel64("M");
    palCpu.store(valueOf(0x2000), 4, valueOf(0x112233));
    palCpu.store(valueOf(0x2004), 4, valueOf(0x445566));
    palCpu.store(valueOf(0x1fff), 1, ONE);
    int[] pal = new int[256];
    int[] out = new int[4];
    new Batch64(palCpu).readIndexedPixels(0x1ffe, 0x2000, pal, out);
    assertEquals(0x112233, out[0]);
    assertEquals(0x445566, out[1]);
  }

  @Test
  void control() {
    for (int f : new int[] {0, 1, 4, 5, 6, 7}) {
      int branch = 2 << 20 | 1 << 15 | f << 12 | 8 << 7 | 99;
      compare(branch, 1, 1);
      compare(branch, -1, 2);
      compare(branch, 1, 2);
    }
    compare(0xabcd01b7, 0, 0);
    compare(0xabcd0197, 0, 0);
    compare(0x008001ef, 0, 0);
    compare(0x000081e7, 65, 0);
    cpu.set(32, ZERO);
    cpu.store(ZERO, 4, valueOf(0x100073));
    batch.run(20);
    assertEquals("EBREAK", cpu.stopReason());
  }

  @Test
  void mmioDispatch() {
    var k = new Kernel64("M");
    int[] slot = new int[1];
    k.setMmio(new Kernel.Mmio() {
      @Override
      public boolean handles(long address) {
        return address == 0x20000000L;
      }

      @Override
      public long read(long address, int bytes) {
        return slot[0];
      }

      @Override
      public void write(long address, int bytes, long value) {
        slot[0] = (int) value + 1;
      }
    });
    // Low-RAM stores/loads still work; MMIO routes to handler; >64-bit addresses unaffected.
    k.store(ZERO, 4, valueOf(42));
    assertEquals(valueOf(42), k.load(ZERO, 4));
    k.store(valueOf(0x20000000L), 4, valueOf(9));
    assertEquals(valueOf(10), k.load(valueOf(0x20000000L), 4));
    var k128 = new Kernel128();
    k128.setMmio(new Kernel.Mmio() {
      @Override public boolean handles(long address) { return true; }
      @Override public long read(long address, int bytes) { return 0; }
      @Override public void write(long address, int bytes, long value) {}
    });
    var huge = ONE.shiftLeft(80);
    k128.store(huge, 4, valueOf(7));
    assertEquals(valueOf(7), k128.load(huge, 4));
  }

  @Test
  void jitCompilesAndMatchesReference() {
    var fastCpu = new Kernel64("M");
    var refCpu = new Kernel64("M");
    var fast = new Batch64(fastCpu);
    int base = 0x10000;
    int data = 0x20000;
    int[] loop = {
        0x00410183, // lb x3, 4(x2) (imm != 0 on load)
        0xfe300ae3, // beq x0, x3, -12 (external backward exit, targetPc < startPc)
        0x00010183, // lb x3, 0(x2)
        0x00011203, // lh x4, 0(x2)
        0x00012283, // lw x5, 0(x2)
        0x00013303, // ld x6, 0(x2)
        0x00014383, // lbu x7, 0(x2)
        0x00015403, // lhu x8, 0(x2)
        0x00016483, // lwu x9, 0(x2)
        0x00010003, // lb x0, 0(x2) (rd==0 skip)
        0x00310023, // sb x3, 0(x2)
        0x00411423, // sh x4, 8(x2)
        0x00512623, // sw x5, 12(x2)
        0x00613823, // sd x6, 16(x2)
        0x00010823, // sb x0, 16(x2) (keep byte 0 non-zero)
        0x12345537, // lui x10, 0x12345
        0x00001597, // auipc x11, 1
        0x00418633, // add x12, x3, x4
        0x404186b3, // sub x13, x3, x4
        0x00419733, // sll x14, x3, x4
        0x0041a7b3, // slt x15, x3, x4
        0x0041b833, // sltu x16, x3, x4
        0x0041c8b3, // xor x17, x3, x4
        0x0041d933, // srl x18, x3, x4
        0x4041d9b3, // sra x19, x3, x4
        0x0041ea33, // or x20, x3, x4
        0x0041fab3, // and x21, x3, x4
        0x00018b13, // addi x22, x3, 0 (pushLong(0))
        0x00518b13, // addi x22, x3, 5
        0x00503c93, // sltiu x25, x0, 5 (unsigned < true)
        0x0051bc93, // sltiu x25, x3, 5 (unsigned < false)
        0xf0018b1b, // addiw x22, x3, -256 (pushInt < -128)
        0x10018b1b, // addiw x22, x3, 256 (pushInt > 127)
        0x00219b93, // slli x23, x3, 2
        0x0051ac13, // slti x24, x3, 5
        0x0051bc93, // sltiu x25, x3, 5
        0x0051cd13, // xori x26, x3, 5
        0x0021dd93, // srli x27, x3, 2
        0x4021de13, // srai x28, x3, 2
        0x0051ee93, // ori x29, x3, 5
        0x0051ff13, // andi x30, x3, 5
        0x00000013, // nop (rd==0)
        0x0041863b, // addw x12, x3, x4
        0x404186bb, // subw x13, x3, x4
        0x0041973b, // sllw x14, x3, x4
        0x0041d93b, // srlw x18, x3, x4
        0x4041d9bb, // sraw x19, x3, x4
        0x00518b1b, // addiw x22, x3, 5
        0x00219b9b, // slliw x23, x3, 2
        0x0021dd9b, // srliw x27, x3, 2
        0x4021de1b, // sraiw x28, x3, 2
        0x02418633, // mul x12, x3, x4
        0x024186bb, // mulw x13, x3, x4
        0x00000663, // beq x0, x0, +12 (internal forward)
        0x00100513, // skipped
        0x00100513, // skipped
        0x00018463, // beq x3, x0, +8
        0x00000013, // nop
        0x0001c463, // blt x3, x0, +8
        0x00000013, // nop
        0x0001d463, // bge x3, x0, +8
        0x00000013, // nop
        0x0001e463, // bltu x3, x0, +8
        0x00000013, // nop
        0x0001f463, // bgeu x3, x0, +8
        0x00000013, // nop
        0x00300863, // beq x0, x3, +16 (external forward exit, not taken)
        0xfff08093, // addi x1, x1, -1
        0x00009063, // placeholder replaced below
        0x00100073, // ebreak
    };
    int backOff = -((loop.length - 2) * 4);
    int bneBack = ((backOff >>> 12 & 1) << 31) | ((backOff >>> 5 & 63) << 25)
        | (0 << 20) | (1 << 15) | (1 << 12) | ((backOff >>> 1 & 15) << 8)
        | ((backOff >>> 11 & 1) << 7) | 99;
    loop[loop.length - 2] = bneBack;

    for (var k : new Kernel64[] {fastCpu, refCpu}) {
      loadProgram(k, base, loop);
      k.set(1, valueOf(75));
      k.set(2, valueOf(data));
      k.store(valueOf(data), 8, valueOf(-5));
    }
    runExact(fastCpu, fast, refCpu, 4200);
    runExact(fastCpu, fast, refCpu, 1200);
    assertEquals("EBREAK", fastCpu.stopReason());
  }

  @Test
  void jitFaultAndSelfModifyingAndValidation() {
    var fastCpu = new Kernel64("M");
    var fast = new Batch64(fastCpu);
    int[] oobLoop = {
        0x00012183, // lw x3, 0(x2)
        0xfff08093, // addi x1, x1, -1
        0xfe009ce3, // bne x1, x0, -8
        0x00100073, // ebreak
    };
    loadProgram(fastCpu, 0x1000, oobLoop);
    fastCpu.set(1, valueOf(70));
    fastCpu.set(2, valueOf(0x2000));
    fast.run(200);
    fastCpu.set(2, valueOf(1L << 30)); // force JitExit -> fallback to cpu.step()
    fastCpu.set(1, valueOf(5));
    fastCpu.set(32, valueOf(0x1000));
    fast.run(10);
    assertEquals(ZERO, fastCpu.x(3));

    var xp = new Kernel64("M");
    var xpRun = new Batch64(xp);
    loadProgram(xp, 0x1000, oobLoop);
    xp.set(1, valueOf(70));
    xp.set(2, valueOf(0x2000));
    xpRun.run(200);
    xp.set(2, valueOf(0x2fff));
    xp.set(1, valueOf(5));
    xp.set(32, valueOf(0x1000));
    xpRun.run(4);

    var smcOther = new Kernel64("M");
    var smcOtherRun = new Batch64(smcOther);
    loadProgram(smcOther, 0x1000, 0x00412023, 0xfff08093, 0xfe009ce3, 0x00100073);
    loadProgram(smcOther, 0x3000, 0x00000013);
    smcOtherRun.run(1);
    smcOther.set(1, valueOf(70));
    smcOther.set(2, valueOf(0x2000));
    smcOther.set(32, valueOf(0x1000));
    smcOtherRun.run(200);
    smcOther.set(2, valueOf(0x3000));
    smcOther.set(1, valueOf(5));
    smcOther.set(32, valueOf(0x1000));
    smcOtherRun.run(10);

    var multi = new Kernel64("M");
    var multiRun = new Batch64(multi);
    loadProgram(multi, 0x1000,
        0xfff08093, 0xfe009ee3,
        0xfff10113, 0xfe011ee3,
        0x0040006f, 0xfff18193, 0xfe019ce3,
        0x00100073);
    multi.set(1, valueOf(70));
    multi.set(2, valueOf(70));
    multi.set(3, valueOf(70));
    multiRun.run(600);

    var exact = new Kernel64("M");
    var exactRun = new Batch64(exact);
    loadProgram(exact, 0x1000, 0xfff08093, 0xfe009ee3);
    exact.set(1, valueOf(70));
    exactRun.run(130);
    exact.set(1, valueOf(5));
    exact.set(32, valueOf(0x1000));
    exactRun.run(10);

    var st = new Kernel64("M");
    var stRun = new Batch64(st);
    loadProgram(st, 0x3000, 0x00000013);
    stRun.run(1);
    loadProgram(st, 0x1000, 0x0020a023, 0x0021a023, 0x00222023);
    st.set(1, valueOf(0x3000));
    st.set(3, valueOf(0x2fff));
    st.set(4, valueOf(1L << 30));
    stRun.run(3);

    var cp = new Kernel64("M");
    var cpRun = new Batch64(cp);
    loadProgram(cp, 0x1ffc, 0x00000013);
    loadProgram(cp, 0x2000, 0xfe000ee3);
    cp.set(32, valueOf(0x2000));
    cpRun.run(2);

    var ma1 = new Kernel64("M");
    loadProgram(ma1, 0x1000, 0x0020006f);
    assertThrows(IllegalArgumentException.class, () -> new Batch64(ma1).run(1));
    var ma2 = new Kernel64("M");
    loadProgram(ma2, 0x1000, 0x00000163);
    assertThrows(IllegalArgumentException.class, () -> new Batch64(ma2).run(1));
    var ma3 = new Kernel64("M");
    loadProgram(ma3, 0x1000, 0x000080e7);
    ma3.set(1, valueOf(2));
    assertThrows(IllegalArgumentException.class, () -> new Batch64(ma3).run(1));

    var smc = new Kernel64("M");
    var smcRun = new Batch64(smc);
    loadProgram(smc, 0x1000, 0x00412023, 0xfff08093, 0xfe009ce3, 0x00100073);
    smc.set(1, valueOf(70));
    smc.set(2, valueOf(0x2000));
    smc.set(4, valueOf(0x00100073));
    smcRun.run(200);
    smc.set(2, valueOf(0x1000));
    smc.set(1, valueOf(5));
    smc.set(32, valueOf(0x1000));
    smcRun.run(10);
    assertEquals("EBREAK", smc.stopReason());

    var smc2 = new Kernel64("M");
    var smc2Run = new Batch64(smc2);
    loadProgram(smc2, 0x1000, 0x0020a023, 0x00000013);
    smc2.set(1, valueOf(0x1004));
    smc2.set(2, valueOf(0x00100073));
    smc2Run.run(2);
    assertEquals("EBREAK", smc2.stopReason());

    int[] dummy = new int[2048];
    assertNull(Jit64.compile(dummy, 0x1000, 0x2000, 3));
    assertNull(Jit64.compile(dummy, 0x1004, 0x1000, 3));
    assertNull(Jit64.compile(dummy, 0x1000, 0x1002, 3));
    assertNull(Jit64.compile(dummy, 0x1000, 0x1000 + 4 * 100, 3));
    dummy[0] = 0;
    assertNull(Jit64.compile(dummy, 0, 4, 3));
    dummy[0] = Jit64.OP_BEQ;
    dummy[1] = 2;
    assertNull(Jit64.compile(dummy, 0, 4, 3));
    byte[] absClass = abstractClassBytes();
    assertThrows(IllegalStateException.class, () -> Jit64.instantiate(absClass));
  }

  private static byte[] abstractClassBytes() {
    var d = ByteBuffer.allocate(128);
    d.putInt(0xCAFEBABE).putShort((short) 0).putShort((short) 49).putShort((short) 5);
    byte[] self = "coreforge/Abs".getBytes(java.nio.charset.StandardCharsets.UTF_8);
    byte[] obj = "java/lang/Object".getBytes(java.nio.charset.StandardCharsets.UTF_8);
    d.put((byte) 1).putShort((short) self.length).put(self);
    d.put((byte) 7).putShort((short) 1);
    d.put((byte) 1).putShort((short) obj.length).put(obj);
    d.put((byte) 7).putShort((short) 3);
    d.putShort((short) 0x0401).putShort((short) 2).putShort((short) 4);
    d.putShort((short) 0).putShort((short) 0).putShort((short) 0).putShort((short) 0);
    return java.util.Arrays.copyOf(d.array(), d.position());
  }

  @Test
  void fallback() {
    for (int word : new int[] {0x02000033, 0x0200101b, 0x1067, 0x2063, 0x4023,
        0x7003, 0x201b, 0x40001033, 0x20006f}) {
      var fresh = new Kernel64();
      var freshRun = new Batch64(fresh);
      fresh.set(32, ZERO);
      fresh.store(ZERO, 4, valueOf(word));
      assertThrows(IllegalArgumentException.class, () -> freshRun.run(1), Integer.toHexString(word));
    }
    var bare = new Kernel64();
    bare.set(32, ONE);
    assertThrows(IllegalArgumentException.class, () -> new Batch64(bare).run(1));
  }
}
