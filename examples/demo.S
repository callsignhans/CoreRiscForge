# Bare-metal smoke test. No stack, runtime, or system calls.
.globl _start
_start:
  li a0, 6
  li a1, 7
  mul a2, a0, a1
  li t0, 0x400
  sw a2, 0(t0)
  amoadd.w a3, a1, (t0)
  sh1add a4, a0, a1
  fcvt.s.w fa0, a2
  fcvt.d.s fa1, fa0
  fadd.d fa2, fa1, fa1
  fcvt.w.d a5, fa2
  li t1, 3
1:
  addi t1, t1, -1
  bnez t1, 1b
  ebreak
