package coreforge.commands.RV64I;

import coreforge.KernelCommand;
import coreforge.Register;
import coreforge.commands.RiscVCommand;
import coreforge.commands.ThreeArgumentCommand;
import coreforge.typesFormat.ImmediateTypeFormat;

@RiscVCommand(opcode = 0b0010010011, type = ImmediateTypeFormat.class)
public class SlliCommand<T extends Register<T>> extends ThreeArgumentCommand<T> {
  public SlliCommand(KernelCommand<T> cpu) {
    super(cpu);
  }

  @Override
  public void startPrecondition() {
    if (argumentTwo >= 64) throw new IllegalArgumentException("Invalid RV64I/Slli encoding");
  }

  @Override
  public void startAction() {
    var argumentOneReg = cpu.readReg(argumentOne);
    var argumentTwoReg = argumentOneReg.createFromUnsignImmutable(argumentTwo & 0b111111);
    cpu.writeReg(result, argumentOneReg.shiftLeft(argumentTwoReg).getVal());
  }
}
