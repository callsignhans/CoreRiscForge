package coreforge.commands.RV32I;

import coreforge.KernelCommand;
import coreforge.Register;
import coreforge.commands.RiscVCommand;
import coreforge.commands.TwoArgumentCommand;
import coreforge.typesFormat.JumpTypeFormat;

/**
 * Represents the R32I {@code JAL} instruction.
 *
 * <p>In RISC-V, this instruction jumps to a PC-relative target and saves the return address. The
 * execution method is currently a stub.
 *
 * @param <T> register implementation used by the kernel
 */
@RiscVCommand(opcode = 0b1101111, type = JumpTypeFormat.class)
public class JalCommand<T extends Register<T>> extends TwoArgumentCommand<T> {

  Register<T> pcReg;
  Register<T> resReg;

  /**
   * Creates the {@code JAL} command for a kernel.
   *
   * @param cpu kernel that provides access to registers and memory
   */
  public JalCommand(KernelCommand<T> cpu) {
    super(cpu);
  }

  @Override
  public void startPrecondition() {
    pcReg = cpu.readReg(32);
    resReg = pcReg.add(pcReg.createFromSignImmutable(argument, 21));
    if (resReg.modulus(resReg.createFromUnsignImmutable(cpu.alignment())).compareZero() != 0) {
      throw new IllegalArgumentException("Result register must allign to 4");
    }
  }

  @Override
  public void startAction() {
    cpu.writeReg(
        result, pcReg.add(pcReg.createFromUnsignImmutable(cpu.instructionSize())).getVal());
    cpu.writeReg(32, resReg.getVal());
  }
}
