package coreforge.commands;

import coreforge.KernelCommand;
import coreforge.Register;
import java.util.function.BiPredicate;

public abstract class BranchCompareCommand<T extends Register<T>> extends ThreeArgumentCommand<T> {

  public BranchCompareCommand(KernelCommand<T> cpu) {
    super(cpu);
  }

  protected final void actionBranchCondition(BiPredicate<Register<T>, Register<T>> funcPredicate) {
    var argumentOneReg = cpu.readReg(result);
    var argumentTwoReg = cpu.readReg(argumentOne);
    if (funcPredicate.test(argumentOneReg, argumentTwoReg)) {
      if ((argumentTwo & (cpu.alignment() - 1)) != 0)
        throw new IllegalArgumentException("Misaligned branch");
      cpu.writeReg(
          32,
          cpu.readReg(32).add(argumentOneReg.createFromSignImmutable(argumentTwo, 13)).getVal());
    }
  }
}
