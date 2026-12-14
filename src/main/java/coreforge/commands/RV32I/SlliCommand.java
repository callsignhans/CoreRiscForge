package coreforge.commands.RV32I;

import coreforge.KernelCommand;
import coreforge.Register;
import coreforge.commands.RiscVCommand;
import coreforge.commands.ThreeArgumentCommand;
import coreforge.typesFormat.ImmediateTypeFormat;

/**
 * Represents the RV32I {@code SLLI} instruction.
 *
 * <p>In RISC-V, this instruction shifts a register left by an immediate amount, filling with zeros.
 * The execution method is currently a stub.
 *
 * @param <T> register implementation used by the kernel
 */
@RiscVCommand(opcode = 0b00000000010010011, type = ImmediateTypeFormat.class)
public class SlliCommand<T extends Register<T>> extends ThreeArgumentCommand<T> {

  /**
   * Creates the {@code SLLI} command for a kernel.
   *
   * @param cpu kernel that provides access to registers and memory
   */
  public SlliCommand(KernelCommand<T> cpu) {
    super(cpu);
  }

  @Override
  public void startPrecondition() {
    var arg = (argumentTwo >>> 5) & 0b1111111;
    if (arg != 0) {
      throw new IllegalArgumentException("Invalid shift amount");
    }
  }

  @Override
  public void startAction() {
    var argumentOneReg = cpu.readReg(argumentOne);
    var argumentTwoReg = argumentOneReg.createFromUnsignImmutable(argumentTwo & 0b11111);
    cpu.writeReg(result, argumentOneReg.shiftLeft(argumentTwoReg).getVal());
  }
}
