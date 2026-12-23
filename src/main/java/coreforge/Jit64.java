package coreforge;

import java.io.ByteArrayOutputStream;
import java.lang.invoke.MethodHandles;
import java.nio.ByteBuffer;
import java.util.*;

/**
 * Compiles hot single-page RV64IM loops into hidden JVM classes (classfile v49, no stack maps
 * required) so HotSpot C2 lowers tight loops directly to native machine code.
 */
final class Jit64 {
  static final int OP_FALLBACK = 0, OP_TRAP = 1, OP_LUI = 2, OP_AUIPC = 3, OP_JAL = 4,
      OP_JALR = 5, OP_BEQ = 6, OP_BNE = 7, OP_BLT = 8, OP_BGE = 9, OP_BLTU = 10, OP_BGEU = 11,
      OP_LB = 12, OP_LH = 13, OP_LW = 14, OP_LD = 15, OP_LBU = 16, OP_LHU = 17, OP_LWU = 18,
      OP_SB = 19, OP_SH = 20, OP_SW = 21, OP_SD = 22, OP_ADD = 23, OP_SUB = 24, OP_SLL = 25,
      OP_SLT = 26, OP_SLTU = 27, OP_XOR = 28, OP_SRL = 29, OP_SRA = 30, OP_OR = 31, OP_AND = 32,
      OP_ADDI = 33, OP_SLLI = 34, OP_SLTI = 35, OP_SLTIU = 36, OP_XORI = 37, OP_SRLI = 38,
      OP_SRAI = 39, OP_ORI = 40, OP_ANDI = 41, OP_ADDW = 42, OP_SUBW = 43, OP_SLLW = 44,
      OP_SRLW = 45, OP_SRAW = 46, OP_ADDIW = 47, OP_SLLIW = 48, OP_SRLIW = 49, OP_SRAIW = 50,
      OP_MUL = 51, OP_MULH = 52, OP_MULHSU = 53, OP_MULHU = 54, OP_DIV = 55, OP_DIVU = 56,
      OP_REM = 57, OP_REMU = 58, OP_MULW = 59, OP_DIVW = 60, OP_DIVUW = 61, OP_REMW = 62,
      OP_REMUW = 63;

  private static final int MAX_INSNS = 96;

  private final List<Object> pool = new ArrayList<>();
  private final Map<String, Integer> utfCache = new HashMap<>();
  private final Map<Long, Integer> longCache = new HashMap<>();
  private final Map<Integer, Integer> intCache = new HashMap<>();
  private final ByteArrayOutputStream code = new ByteArrayOutputStream(1024);

  private Jit64() {}

  private int utf(String s) {
    return utfCache.computeIfAbsent(s, k -> {
      pool.add(new Object[] {1, k});
      return pool.size();
    });
  }

  private int cls(String name) {
    int n = utf(name);
    pool.add(new Object[] {7, n});
    return pool.size();
  }

  private int nat(String name, String desc) {
    int n = utf(name), d = utf(desc);
    pool.add(new Object[] {12, n, d});
    return pool.size();
  }

  private int methodRef(int c, String name, String desc) {
    int nt = nat(name, desc);
    pool.add(new Object[] {10, c, nt});
    return pool.size();
  }

  private int fieldRef(int c, String name, String desc) {
    int nt = nat(name, desc);
    pool.add(new Object[] {9, c, nt});
    return pool.size();
  }

  private int longConst(long v) {
    return longCache.computeIfAbsent(v, k -> {
      pool.add(new Object[] {5, k});
      pool.add(null);
      return pool.size() - 1;
    });
  }

  private void emit(int op) { code.write(op); }
  private void emit1(int op, int a) { code.write(op); code.write(a); }
  private void emit2(int op, int s) { code.write(op); code.write(s >>> 8); code.write(s); }
  private void emit11(int op, int a, int b) { code.write(op); code.write(a); code.write(b); }

  private void patch2(int pos, int rel) {
    byte[] raw = code.toByteArray();
    raw[pos] = (byte) (rel >>> 8);
    raw[pos + 1] = (byte) rel;
    code.reset();
    code.writeBytes(raw);
  }

  private int intConst(int v) {
    return intCache.computeIfAbsent(v, k -> {
      pool.add(new Object[] {3, k});
      return pool.size();
    });
  }

  private void pushInt(int v) {
    if (v >= -128 && v <= 127) emit1(16, v & 255);
    else if (v <= 32767) emit2(17, v);
    else emit2(19, intConst(v)); // ldc_w
  }

  private void pushLong(long v) {
    if (v == 0) emit(9);
    else emitLdc(longConst(v));
  }

  private void emitLdc(int idx) { emit2(20, idx); } // ldc2_w

  private void lload(int slot) { emit1(22, slot); }
  private void lstore(int slot) { emit1(55, slot); }

  static Batch64.Loop compile(int[] decodedPage, int startPc, int endPc, int alignmentMask) {
    if ((startPc & ~4095) != (endPc & ~4095) || startPc >= endPc) return null;
    int len = ((endPc - startPc) >>> 2) + 1;
    if (len < 2 || len > MAX_INSNS) return null;
    int startSlot = (startPc & 4095) >>> 1;
    boolean[] used = new boolean[32];
    boolean[] written = new boolean[32];
    for (int i = 0; i < len; i++) {
      int info = decodedPage[startSlot + (i << 1)];
      int imm = decodedPage[startSlot + (i << 1) + 1];
      int op = info & 63;
      if (!supported(op)) return null;
      if (op >= OP_BEQ && op <= OP_BGEU) {
        int target = startPc + (i << 2) + imm;
        if ((target & alignmentMask) != 0) return null;
      }
      int rd = info >>> 6 & 31, rs1 = info >>> 11 & 31, rs2 = info >>> 16 & 31;
      if (readsRs1(op) && rs1 != 0) used[rs1] = true;
      if (readsRs2(op) && rs2 != 0) used[rs2] = true;
      if (writesRd(op) && rd != 0) {
        used[rd] = true;
        written[rd] = true;
      }
    }
    return new Jit64().build(decodedPage, startPc, len, used, written);
  }

  private static boolean supported(int op) {
    return op == OP_LUI || op == OP_AUIPC || (op >= OP_BEQ && op <= OP_SRAIW)
        || op == OP_MUL || op == OP_MULW;
  }

  private static boolean readsRs1(int op) {
    return op != OP_LUI && op != OP_AUIPC;
  }

  private static boolean readsRs2(int op) {
    return (op >= OP_BEQ && op <= OP_BGEU) || (op >= OP_SB && op <= OP_SD)
        || (op >= OP_ADD && op <= OP_AND) || (op >= OP_ADDW && op <= OP_SRAW)
        || op == OP_MUL || op == OP_MULW;
  }

  private static boolean writesRd(int op) {
    return !(op >= OP_BEQ && op <= OP_BGEU) && !(op >= OP_SB && op <= OP_SD);
  }

  private static int exitSlot(Map<Integer, Integer> map, List<int[]> stubs, int targetPc) {
    return map.computeIfAbsent(targetPc, k -> {
      stubs.add(new int[] {k});
      return stubs.size() - 1;
    });
  }

  private Batch64.Loop build(int[] decodedPage, int startPc, int len, boolean[] used, boolean[] written) {
    int objCls = cls("java/lang/Object");
    int selfCls = cls("coreforge/JitLoop");
    int loopIfc = cls("coreforge/Batch64$Loop");
    int batchCls = cls("coreforge/Batch64");
    int exitCls = cls("coreforge/Batch64$JitExit");
    int objInit = methodRef(objCls, "<init>", "()V");
    int trapPcField = fieldRef(batchCls, "trapPc", "J");
    int jitCountField = fieldRef(batchCls, "jitCount", "I");
    int loadMethods[] = {
        methodRef(batchCls, "jitLb", "(JII)J"),
        methodRef(batchCls, "jitLh", "(JII)J"),
        methodRef(batchCls, "jitLw", "(JII)J"),
        methodRef(batchCls, "jitLd", "(JII)J"),
        methodRef(batchCls, "jitLbu", "(JII)J"),
        methodRef(batchCls, "jitLhu", "(JII)J"),
        methodRef(batchCls, "jitLwu", "(JII)J"),
    };
    int storeMethods[] = {
        methodRef(batchCls, "jitSb", "(JJII)V"),
        methodRef(batchCls, "jitSh", "(JJII)V"),
        methodRef(batchCls, "jitSw", "(JJII)V"),
        methodRef(batchCls, "jitSd", "(JJII)V"),
    };
    int cmpUnsigned = methodRef(cls("java/lang/Long"), "compareUnsigned", "(JJ)I");
    int codeName = utf("Code");
    int initName = utf("<init>"), initDesc = utf("()V");
    int runName = utf("run"), runDesc = utf("([JILcoreforge/Batch64;)I");

    int[] regSlot = new int[32];
    int nextSlot = 5; // 0=this, 1=x[], 2=budget, 3=self, 4=count
    for (int r = 1; r < 32; r++)
      if (used[r]) {
        regSlot[r] = nextSlot;
        nextSlot += 2;
      }

    // Prologue: count = 0; load used registers into locals.
    emit(3); // iconst_0
    emit1(54, 4); // istore 4
    for (int r = 1; r < 32; r++)
      if (used[r]) {
        emit(43); // aload_1 (x)
        pushInt(r);
        emit(47); // laload
        lstore(regSlot[r]);
      }

    int bodyStart = code.size();
    int[] insnPos = new int[len];
    List<int[]> branchPatches = new ArrayList<>(); // [pos, targetIdx, isExit]
    List<int[]> exitStubs = new ArrayList<>(); // [targetPc, ...]
    Map<Integer, Integer> exitTargets = new HashMap<>();
    // Guard against exceeding budget on the very first iteration (no overshoot).
    emit1(21, 2); // iload 2 (budget)
    pushInt(len);
    branchPatches.add(new int[] {code.size() + 1, exitSlot(exitTargets, exitStubs, startPc), 1});
    emit2(161, 0); // if_icmplt exit(startPc)

    int startSlot = (startPc & 4095) >>> 1;
    int pageIdx = startPc >>> 12;
    for (int i = 0; i < len; i++) {
      insnPos[i] = code.size();
      int pc = startPc + (i << 2);
      int info = decodedPage[startSlot + (i << 1)];
      int imm = decodedPage[startSlot + (i << 1) + 1];
      int op = info & 63;
      int rd = info >>> 6 & 31, rs1 = info >>> 11 & 31, rs2 = info >>> 16 & 31;

      if (op >= OP_BEQ && op <= OP_BGEU) {
        int targetPc = pc + imm;
        int targetIdx = (targetPc - startPc) >>> 2;
        boolean internal = targetPc >= startPc && targetPc < startPc + (len << 2);
        emit11(132, 4, 1); // iinc 4, 1
        int patchAt;
        if (op == OP_BEQ || op == OP_BNE) {
          pushReg(rs1, regSlot);
          pushReg(rs2, regSlot);
          emit(148); // lcmp
          patchAt = code.size() + 1;
          emit2(op == OP_BEQ ? 153 : 154, 0); // ifeq / ifne
        } else if (op == OP_BLT || op == OP_BGE) {
          pushReg(rs1, regSlot);
          pushReg(rs2, regSlot);
          emit(148); // lcmp
          patchAt = code.size() + 1;
          emit2(op == OP_BLT ? 155 : 156, 0); // iflt / ifge
        } else {
          pushReg(rs1, regSlot);
          pushReg(rs2, regSlot);
          emit2(184, cmpUnsigned); // invokestatic Long.compareUnsigned
          patchAt = code.size() + 1;
          emit2(op == OP_BLTU ? 155 : 156, 0); // iflt / ifge
        }
        if (internal && targetIdx <= i) {
          // Backedge: check budget before looping back to targetIdx.
          int skip = code.size() + 1;
          emit2(167, 0); // goto fallthrough
          int checkPos = code.size();
          patch2(patchAt, checkPos - (patchAt - 1));
          emit1(21, 4); // iload 4 (count)
          pushInt(len - targetIdx);
          emit(96); // iadd
          emit1(21, 2); // iload 2 (budget)
          branchPatches.add(new int[] {code.size() + 1, exitSlot(exitTargets, exitStubs, targetPc), 1});
          emit2(163, 0); // if_icmpgt exit(targetPc)
          emit2(167, insnPos[targetIdx] - code.size());
          patch2(skip, code.size() - (skip - 1));
        } else if (internal) {
          branchPatches.add(new int[] {patchAt, targetIdx, 0});
        } else {
          branchPatches.add(new int[] {patchAt, exitSlot(exitTargets, exitStubs, targetPc), 1});
        }
        continue;
      }

      if (op >= OP_LB && op <= OP_LWU) {
        if (rd != 0) {
          emit(45); // aload_3 (self)
          pushReg(rs1, regSlot);
          if (imm != 0) {
            pushLong(imm);
            emit(97); // ladd
          }
          pushInt(pc);
          emit1(21, 4); // iload 4 (count before this insn)
          emit2(182, loadMethods[op - OP_LB]); // invokevirtual jitL*
          lstore(regSlot[rd]);
        }
        emit11(132, 4, 1); // iinc 4, 1
        continue;
      }

      if (op >= OP_SB && op <= OP_SD) {
        emit(45); // aload_3 (self)
        pushReg(rs1, regSlot);
        if (imm != 0) {
          pushLong(imm);
          emit(97); // ladd
        }
        pushReg(rs2, regSlot);
        pushInt(pc);
        emit1(21, 4); // iload 4 (count before this insn)
        emit2(182, storeMethods[op - OP_SB]); // invokevirtual jitS*
        emit11(132, 4, 1); // iinc 4, 1
        continue;
      }

      emit11(132, 4, 1); // iinc 4, 1
      if (rd == 0) continue;
      emitAlu(op, pc, rs1, rs2, imm, regSlot, cmpUnsigned);
      lstore(regSlot[rd]);
    }

    // Fallthrough exit after endPc.
    int endExit = startPc + (len << 2);
    emitExit(endExit, written, regSlot, trapPcField);
    int bodyEnd = code.size();

    // Exception handler for Batch64.JitExit thrown by jitL*/jitS*.
    int handlerPos = code.size();
    emit(87); // pop exception
    for (int r = 1; r < 32; r++)
      if (written[r]) {
        emit(43); // aload_1 (x)
        pushInt(r);
        lload(regSlot[r]);
        emit(80); // lastore
      }
    emit(45); // aload_3 (self)
    emit2(180, jitCountField); // getfield jitCount
    emit(172); // ireturn

    // Exit stubs for external branch targets and budget-exceeded backedges.
    int[] exitPos = new int[exitStubs.size()];
    for (int s = 0; s < exitStubs.size(); s++) {
      exitPos[s] = code.size();
      emitExit(exitStubs.get(s)[0], written, regSlot, trapPcField);
    }

    for (int[] patch : branchPatches) {
      int at = patch[0];
      int target = patch[2] == 1 ? exitPos[patch[1]] : insnPos[patch[1]];
      patch2(at, target - (at - 1));
    }

    byte[] classBytes =
        buildClassFile(
            selfCls, objCls, loopIfc, exitCls, initName, initDesc, objInit, runName, runDesc,
            codeName, nextSlot, bodyStart, bodyEnd, handlerPos);
    return instantiate(classBytes);
  }

  static Batch64.Loop instantiate(byte[] classBytes) {
    try {
      Class<?> cls = MethodHandles.lookup().defineHiddenClass(classBytes, true).lookupClass();
      return (Batch64.Loop) cls.getDeclaredConstructor().newInstance();
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException("Failed to compile RV64 loop", e);
    }
  }

  private void emitExit(int exitPc, boolean[] written, int[] regSlot, int trapPcField) {
    for (int r = 1; r < 32; r++)
      if (written[r]) {
        emit(43); // aload_1 (x)
        pushInt(r);
        lload(regSlot[r]);
        emit(80); // lastore
      }
    emit(45); // aload_3 (self)
    pushLong(exitPc);
    emit2(181, trapPcField); // putfield trapPc
    emit1(21, 4); // iload 4 (count)
    emit(172); // ireturn
  }

  private void pushReg(int r, int[] regSlot) {
    if (r == 0) emit(9); // lconst_0
    else lload(regSlot[r]);
  }

  private void emitAlu(
      int op, int pc, int rs1, int rs2, int imm, int[] regSlot, int cmpUnsigned) {
    switch (op) {
      case OP_LUI -> pushLong(imm);
      case OP_AUIPC -> pushLong(pc + (long) imm);
      case OP_ADD -> { pushReg(rs1, regSlot); pushReg(rs2, regSlot); emit(97); }
      case OP_SUB -> { pushReg(rs1, regSlot); pushReg(rs2, regSlot); emit(101); }
      case OP_SLL -> { pushReg(rs1, regSlot); pushReg(rs2, regSlot); emit(136); emit(121); }
      case OP_SRL -> { pushReg(rs1, regSlot); pushReg(rs2, regSlot); emit(136); emit(125); }
      case OP_SRA -> { pushReg(rs1, regSlot); pushReg(rs2, regSlot); emit(136); emit(123); }
      case OP_XOR -> { pushReg(rs1, regSlot); pushReg(rs2, regSlot); emit(131); }
      case OP_OR -> { pushReg(rs1, regSlot); pushReg(rs2, regSlot); emit(129); }
      case OP_AND -> { pushReg(rs1, regSlot); pushReg(rs2, regSlot); emit(127); }
      case OP_SLT -> emitSlt(rs1, rs2, 0, false, false, regSlot, cmpUnsigned);
      case OP_SLTU -> emitSlt(rs1, rs2, 0, false, true, regSlot, cmpUnsigned);
      case OP_ADDI -> { pushReg(rs1, regSlot); pushLong(imm); emit(97); }
      case OP_SLLI -> { pushReg(rs1, regSlot); pushInt(imm & 63); emit(121); }
      case OP_SRLI -> { pushReg(rs1, regSlot); pushInt(imm & 63); emit(125); }
      case OP_SRAI -> { pushReg(rs1, regSlot); pushInt(imm & 63); emit(123); }
      case OP_SLTI -> emitSlt(rs1, 0, imm, true, false, regSlot, cmpUnsigned);
      case OP_SLTIU -> emitSlt(rs1, 0, imm, true, true, regSlot, cmpUnsigned);
      case OP_XORI -> { pushReg(rs1, regSlot); pushLong(imm); emit(131); }
      case OP_ORI -> { pushReg(rs1, regSlot); pushLong(imm); emit(129); }
      case OP_ANDI -> { pushReg(rs1, regSlot); pushLong(imm); emit(127); }
      case OP_ADDW -> { pushReg(rs1, regSlot); emit(136); pushReg(rs2, regSlot); emit(136); emit(96); emit(133); }
      case OP_SUBW -> { pushReg(rs1, regSlot); emit(136); pushReg(rs2, regSlot); emit(136); emit(100); emit(133); }
      case OP_SLLW -> { pushReg(rs1, regSlot); emit(136); pushReg(rs2, regSlot); emit(136); emit(120); emit(133); }
      case OP_SRLW -> { pushReg(rs1, regSlot); emit(136); pushReg(rs2, regSlot); emit(136); emit(124); emit(133); }
      case OP_SRAW -> { pushReg(rs1, regSlot); emit(136); pushReg(rs2, regSlot); emit(136); emit(122); emit(133); }
      case OP_ADDIW -> { pushReg(rs1, regSlot); emit(136); pushInt(imm); emit(96); emit(133); }
      case OP_SLLIW -> { pushReg(rs1, regSlot); emit(136); pushInt(imm & 31); emit(120); emit(133); }
      case OP_SRLIW -> { pushReg(rs1, regSlot); emit(136); pushInt(imm & 31); emit(124); emit(133); }
      case OP_SRAIW -> { pushReg(rs1, regSlot); emit(136); pushInt(imm & 31); emit(122); emit(133); }
      case OP_MUL -> { pushReg(rs1, regSlot); pushReg(rs2, regSlot); emit(105); }
      default -> { pushReg(rs1, regSlot); emit(136); pushReg(rs2, regSlot); emit(136); emit(104); emit(133); }
    }
  }

  private void emitSlt(
      int rs1, int rs2, int imm, boolean isImm, boolean unsigned, int[] regSlot, int cmpUnsigned) {
    pushReg(rs1, regSlot);
    if (isImm) pushLong(imm);
    else pushReg(rs2, regSlot);
    if (unsigned) emit2(184, cmpUnsigned);
    else emit(148);
    emit2(155, 7); // iflt +7 -> lconst_1
    emit(9); // lconst_0
    emit2(167, 4); // goto +4 -> end
    emit(10); // lconst_1
  }

  private byte[] buildClassFile(
      int selfCls, int objCls, int loopIfc, int exitCls, int initName, int initDesc, int objInit,
      int runName, int runDesc, int codeName, int maxLocals, int bodyStart, int bodyEnd,
      int handlerPos) {
    byte[] body = code.toByteArray();
    var d = ByteBuffer.allocate(4096 + body.length);
    d.putInt(0xCAFEBABE);
    d.putShort((short) 0);
    d.putShort((short) 49);
    d.putShort((short) (pool.size() + 1));
    for (Object entry : pool) {
      if (entry == null) continue;
      Object[] e = (Object[]) entry;
      int tag = (int) e[0];
      d.put((byte) tag);
      switch (tag) {
        case 1 -> {
          byte[] utf = ((String) e[1]).getBytes(java.nio.charset.StandardCharsets.UTF_8);
          d.putShort((short) utf.length);
          d.put(utf);
        }
        case 3 -> d.putInt((int) e[1]);
        case 5 -> d.putLong((long) e[1]);
        case 7 -> d.putShort((short) (int) e[1]);
        default -> {
          d.putShort((short) (int) e[1]);
          d.putShort((short) (int) e[2]);
        }
      }
    }
    d.putShort((short) 0x0031); // public final
    d.putShort((short) selfCls);
    d.putShort((short) objCls);
    d.putShort((short) 1);
    d.putShort((short) loopIfc);
    d.putShort((short) 0); // fields
    d.putShort((short) 2); // methods: <init>, run

    // <init>
    d.putShort((short) 0x0001);
    d.putShort((short) initName);
    d.putShort((short) initDesc);
    d.putShort((short) 1);
    d.putShort((short) codeName);
    d.putInt(17);
    d.putShort((short) 1);
    d.putShort((short) 1);
    d.putInt(5);
    d.put((byte) 42); // aload_0
    d.put((byte) 183); // invokespecial Object.<init>
    d.putShort((short) objInit);
    d.put((byte) 177); // return
    d.putShort((short) 0);
    d.putShort((short) 0);

    // run
    d.putShort((short) 0x0001);
    d.putShort((short) runName);
    d.putShort((short) runDesc);
    d.putShort((short) 1);
    d.putShort((short) codeName);
    d.putInt(2 + 2 + 4 + body.length + 2 + 8 + 2);
    d.putShort((short) 8); // maxStack
    d.putShort((short) maxLocals);
    d.putInt(body.length);
    d.put(body);
    d.putShort((short) 1); // exception table
    d.putShort((short) bodyStart);
    d.putShort((short) bodyEnd);
    d.putShort((short) handlerPos);
    d.putShort((short) exitCls);
    d.putShort((short) 0); // code attrs
    d.putShort((short) 0); // class attrs
    return Arrays.copyOf(d.array(), d.position());
  }
}
