package coreforge.commands.RV32I;

import coreforge.KernelCommand;
import coreforge.Register;
import coreforge.commands.RiscVCommand;
import coreforge.commands.ThreeArgumentCommand;
import coreforge.typesFormat.ImmediateTypeFormat;

/**
 * Represents the RV32I {@code ADDI} instruction.
 *
 * <p>
 * In RISC-V, this instruction adds a sign-extended immediate to a register
 * value.
 * The execution method is currently a stub.
 *
 * @param <T> register implementation used by the kernel
 */
@RiscVCommand(opcode = 0b0000010011, type = ImmediateTypeFormat.class)
public class AddiCommand<T extends Register<T>> extends ThreeArgumentCommand<T> {
    /**
     * Creates the {@code ADDI} command for a kernel.
     *
     * @param cpu kernel that provides access to registers and memory
     */
    public AddiCommand(KernelCommand<T> cpu) {
        super(cpu);
    }

    @Override
    public void startPrecondition() {

    }

    @Override
    public void startAction() {
        var argumentOneReg = cpu.readReg(argumentOne);
        var argumentTwoReg = argumentOneReg.createFromSignImmutable(argumentTwo, 12);
        cpu.writeReg(result, argumentOneReg.add(argumentTwoReg).getVal());
    }
}
