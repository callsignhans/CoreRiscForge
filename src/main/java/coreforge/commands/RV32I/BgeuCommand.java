package coreforge.commands.RV32I;

import coreforge.KernelCommand;
import coreforge.Register;
import coreforge.commands.BranchCompareCommand;
import coreforge.commands.RiscVCommand;
import coreforge.typesFormat.BranchTypeFormat;

/**
 * Represents the RV32I {@code BGEU} instruction.
 *
 * <p>
 * In RISC-V, this instruction branches if the first unsigned register value is
 * greater than or
 * equal to the second.
 * The execution method is currently a stub.
 *
 * @param <T> register implementation used by the kernel
 */
@RiscVCommand(opcode = 0b1111100011, type = BranchTypeFormat.class)
public class BgeuCommand<T extends Register<T>> extends BranchCompareCommand<T> {
    /**
     * Creates the {@code BGEU} command for a kernel.
     *
     * @param cpu kernel that provides access to registers and memory
     */
    public BgeuCommand(KernelCommand<T> cpu) {
        super(cpu);
    }

    @Override
    public void startPrecondition() {

    }

    @Override
    public void startAction() {
        this.actionBranchCondition((Register<T> t1, Register<T> t2) -> {
            var eqZeroOne = t1.compareZero();
            var eqZeroTwo = t2.compareZero();
            return (eqZeroOne > eqZeroTwo) || ((eqZeroOne == eqZeroTwo) && t1.isGreaterRegisterhan(t2));
        });
    }
}
