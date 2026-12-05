package coreforge.commands.RV32I;

import coreforge.KernelCommand;
import coreforge.Register;
import coreforge.commands.RiscVCommand;
import coreforge.commands.ThreeArgumentCommand;
import coreforge.typesFormat.ImmediateTypeFormat;

/**
 * Represents the RV32I {@code LB} instruction.
 *
 * <p>In RISC-V, this instruction loads a byte from memory and sign-extends it. The execution method
 * is currently a stub.
 *
 * @param <T> register implementation used by the kernel
 */
@RiscVCommand(opcode = 0b0000000011, type = ImmediateTypeFormat.class)
public class LbCommand<T extends Register<T>> extends ThreeArgumentCommand<T> {

  /**
   * Creates the {@code LB} command for a kernel.
   *
   * @param cpu kernel that provides access to registers and memory
   */
  public LbCommand(KernelCommand<T> cpu) {
    super(cpu);
  }

  @Override
  public void startPrecondition() {}

  @Override
  public void startAction() {
    var address = cpu.readReg(argumentOne);
    address = address.add(address.createFromSignImmutable(argumentTwo, 12)).getVal();
    var value = ((int) cpu.readRamByte(address)) & 0x000000ff;
    cpu.writeReg(result, address.createFromSignImmutable(value, 8).getVal());
  }
}
