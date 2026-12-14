package coreforge.commands.RV32I;

import coreforge.KernelCommand;
import coreforge.Register;
import coreforge.commands.RiscVCommand;
import coreforge.commands.ThreeArgumentCommand;
import coreforge.typesFormat.ImmediateTypeFormat;

/**
 * Represents the RV32I {@code SRAI} instruction.
 *
 * <p>In RISC-V, this instruction shifts a register right arithmetically or logically by an
 * immediate amount. The execution method is currently a stub.
 *
 * @param <T> register implementation used by the kernel
 */
@RiscVCommand(opcode = 0b1010010011, type = ImmediateTypeFormat.class)
public class SriCommand<T extends Register<T>> extends ThreeArgumentCommand<T> {

  /**
   * Creates the {@code SRAI} command for a kernel.
   *
   * @param cpu kernel that provides access to registers and memory
   */
  public SriCommand(KernelCommand<T> cpu) {
    super(cpu);
  }

  @Override
  public void startPrecondition() {
    var arg = (argumentTwo >>> 5) & 0b1111111;
    if (arg != 0 && arg != 0b0100000) {
      throw new IllegalArgumentException("Invalid shift amount");
    }
  }

  @Override
  public void startAction() {
    var argumentOneReg = cpu.readReg(argumentOne);
    var argumentTwoReg = argumentOneReg.createFromUnsignImmutable(argumentTwo & 0b11111);
    if (((argumentTwo >>> 5) & 0b1111111) == 0) {
      cpu.writeReg(result, argumentOneReg.shiftRightUnsigned(argumentTwoReg).getVal());
    } else if (((argumentTwo >>> 5) & 0b1111111) == 0b0100000) {
      cpu.writeReg(result, argumentOneReg.shiftRight(argumentTwoReg).getVal());
    } else {
      throw new IllegalArgumentException();
    }
  }
}
