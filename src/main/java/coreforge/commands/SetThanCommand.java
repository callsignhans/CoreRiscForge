package coreforge.commands;

import coreforge.KernelCommand;
import coreforge.Register;
import java.util.function.BiPredicate;

public abstract class SetThanCommand<T extends Register<T>> extends ThreeArgumentCommand<T> {

  public SetThanCommand(KernelCommand<T> cpu) {
    super(cpu);
  }

  protected final void actionSetThan(BiPredicate<Register<T>, Register<T>> funcPredicate) {
    var argumentOneReg = cpu.readReg(argumentOne);
    var argumentTwoReg = cpu.readReg(argumentTwo);
    if (funcPredicate.test(argumentOneReg, argumentTwoReg)) {
      cpu.writeReg(result, argumentOneReg.createFromUnsignImmutable(1).getVal());
    } else {
      cpu.writeReg(result, argumentOneReg.createFromUnsignImmutable(0).getVal());
    }
  }
}
