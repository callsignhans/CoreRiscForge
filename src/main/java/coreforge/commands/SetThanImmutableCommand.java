package coreforge.commands;

import coreforge.KernelCommand;
import coreforge.Register;
import java.util.function.BiPredicate;

public abstract class SetThanImmutableCommand<T extends Register<T>>
    extends ThreeArgumentCommand<T> {

  public SetThanImmutableCommand(KernelCommand<T> cpu) {
    super(cpu);
  }

  protected final void actionSetThan(BiPredicate<Register<T>, Register<T>> funcPredicate) {
    var argumentOneReg = cpu.readReg(argumentOne);
    var argumentTwoReg = argumentOneReg.createFromSignImmutable(argumentTwo, 12);
    if (funcPredicate.test(argumentOneReg, argumentTwoReg)) {
      cpu.writeReg(result, argumentOneReg.createFromUnsignImmutable(1).getVal());
    } else {
      cpu.writeReg(result, argumentOneReg.createFromUnsignImmutable(0).getVal());
    }
  }
}
