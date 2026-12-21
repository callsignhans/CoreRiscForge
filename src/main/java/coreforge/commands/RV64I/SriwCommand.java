package coreforge.commands.RV64I;

import coreforge.KernelCommand;
import coreforge.Register;
import coreforge.commands.RiscVCommand;
import coreforge.commands.ThreeArgumentCommand;
import coreforge.typesFormat.ImmediateTypeFormat;

@RiscVCommand(opcode = 0b1010011011, type = ImmediateTypeFormat.class)
public class SriwCommand<T extends Register<T>> extends ThreeArgumentCommand<T> {
  /**
   * Creates the {@code SRAI} command for a kernel.
   *
   * @param cpu kernel that provides access to registers and memory
   */
  public SriwCommand(KernelCommand<T> cpu) {
    super(cpu);
  }

  @Override
  public void startPrecondition() {}

  @Override
  public void startAction() {
    var argumentOneReg = cpu.readReg(argumentOne);
    var argumentTwoReg = argumentOneReg.createFromUnsignImmutable(argumentTwo & 0b11111);
    var wordShift = argumentOneReg.createFromUnsignImmutable(cpu.xlen() == 128 ? 96 : 32);

    if (((argumentTwo >>> 5) & 0b1111111) == 0) {
      cpu.writeReg(
          result,
          argumentOneReg
              .shiftLeft(wordShift)
              .shiftRightUnsigned(wordShift)
              .shiftRightUnsigned(argumentTwoReg)
              .shiftLeft(wordShift)
              .shiftRight(wordShift)
              .getVal());
    } else if (((argumentTwo >>> 5) & 0b1111111) == 0b0100000) {
      cpu.writeReg(
          result,
          argumentOneReg
              .shiftLeft(wordShift)
              .shiftRight(wordShift)
              .shiftRight(argumentTwoReg)
              .getVal());
    } else {
      throw new IllegalArgumentException();
    }
  }
}
