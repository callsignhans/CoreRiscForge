package coreforge.commands.RV64I;

import coreforge.KernelCommand;
import coreforge.Register;
import coreforge.commands.RiscVCommand;
import coreforge.commands.ThreeArgumentCommand;
import coreforge.typesFormat.ImmediateTypeFormat;

/**
 * Represents the RV64I {@code ADDIW} instruction.
 *
 * <p>In RISC-V, this instruction adds a sign-extended 12-bit immediate to the low 32 bits of a
 * register and writes the sign-extended 32-bit result to the destination register.
 *
 * @param <T> register implementation used by the kernel
 */
@RiscVCommand(opcode = 0b0000011011, type = ImmediateTypeFormat.class)
public class AddiwCommand<T extends Register<T>> extends ThreeArgumentCommand<T> {
    /**
     * Creates the {@code ADDIW} command for a kernel.
     *
     * @param cpu kernel that provides access to registers and memory
     */
    public AddiwCommand(KernelCommand<T> cpu) {
        super(cpu);
    }

    @Override
    public void startPrecondition() {

    }

    @Override
    public void startAction() {
        var argumentOneReg = cpu.readReg(argumentOne);
        var argumentTwoReg = argumentOneReg.createFromSignImmutable(argumentTwo, 12);
        var sumReg = argumentOneReg.add(argumentTwoReg);
        var wordShift = argumentOneReg.createFromUnsignImmutable(32);
        // Move bit 31 into the sign position and back to sign-extend the low 32 bits.
        cpu.writeReg(result, sumReg.shiftLeft(wordShift).shiftRight(wordShift).getVal());
    }
}