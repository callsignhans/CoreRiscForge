package coreforge.commands.RV32I;

import coreforge.KernelCommand;
import coreforge.Register;
import coreforge.commands.RiscVCommand;
import coreforge.commands.ThreeArgumentCommand;
import coreforge.typesFormat.ImmediateTypeFormat;

/**
 * Represents the RV32I {@code JALR} instruction.
 *
 * <p>In RISC-V, this instruction jumps to a register-relative target and saves the return address.
 * The execution method is currently a stub.
 *
 * @param <T> register implementation used by the kernel
 */
@RiscVCommand(opcode = 0b0001100111, type = ImmediateTypeFormat.class)
public class JalrCommand<T extends Register<T>> extends ThreeArgumentCommand<T> {

  /**
   * Creates the {@code JALR} command for a kernel.
   *
   * @param cpu kernel that provides access to registers and memory
   */
  public JalrCommand(KernelCommand<T> cpu) {
    super(cpu);
  }

  @Override
  public void startPrecondition() {
    var base = cpu.readReg(argumentOne);
    var target = base.add(base.createFromSignImmutable(argumentTwo, 12));
    if (target.and(base.createFromUnsignImmutable(cpu.alignment() - 2)).compareZero() != 0)
      throw new IllegalArgumentException("Misaligned JALR");
  }

  @Override
  public void startAction() {
    var pcReg = cpu.readReg(32);
    var argumentOneReg = cpu.readReg(argumentOne);
    cpu.writeReg(
        result, pcReg.add(pcReg.createFromUnsignImmutable(cpu.instructionSize())).getVal());
    cpu.writeReg(
        32,
        argumentOneReg
            .add(pcReg.createFromSignImmutable(argumentTwo, 12))
            .and(pcReg.createFromSignImmutable(~1, 4))
            .getVal());
  }
}
