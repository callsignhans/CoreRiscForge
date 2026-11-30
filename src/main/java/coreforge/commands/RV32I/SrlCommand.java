package coreforge.commands.RV32I;

import coreforge.KernelCommand;
import coreforge.Register;
import coreforge.commands.RiscVCommand;
import coreforge.commands.ThreeArgumentCommand;
import coreforge.typesFormat.RegisterTypeFormat;

/**
 * Represents the RV32I {@code SRL} instruction.
 *
 * <p>
 * In RISC-V, this instruction shifts a register right logically by a
 * register-specified amount.
 * The execution method is currently a stub.
 *
 * @param <T> register implementation used by the kernel
 */
@RiscVCommand(opcode = 0b00000001010110011, type = RegisterTypeFormat.class)
public class SrlCommand<T extends Register<T>> extends ThreeArgumentCommand<T> {
    /**
     * Creates the {@code SRL} command for a kernel.
     *
     * @param cpu kernel that provides access to registers and memory
     */
    public SrlCommand(KernelCommand<T> cpu) {
        super(cpu);
    }

    @Override
    public void startPrecondition() {

    }

    @Override
    public void startAction() {
        var argumentOneReg = cpu.readReg(argumentOne);
        var argumentTwoReg = cpu.readReg(argumentTwo)
                .and(argumentOneReg.createFromUnsignImmutable(0b11111));
        cpu.writeReg(result, argumentOneReg.shiftRightUnsigned(argumentTwoReg).getVal());
    }
}
