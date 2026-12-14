package coreforge.commands.RV64I;

import coreforge.KernelCommand;
import coreforge.Register;
import coreforge.commands.RiscVCommand;
import coreforge.commands.ThreeArgumentCommand;
import coreforge.typesFormat.ImmediateTypeFormat;

@RiscVCommand(opcode = 0b0010011011, type = ImmediateTypeFormat.class)
public class SlliwCommand<T extends Register<T>> extends ThreeArgumentCommand<T> {
    /**
     * Creates the {@code SLLI} command for a kernel.
     *
     * @param cpu kernel that provides access to registers and memory
     */
    public SlliwCommand(KernelCommand<T> cpu) {
        super(cpu);
    }

    @Override
    public void startPrecondition() {

    }

    @Override
    public void startAction() {
        var argumentOneReg = cpu.readReg(argumentOne);
        var wordShift = argumentOneReg.createFromUnsignImmutable(32);
        var argumentTwoReg = argumentOneReg.createFromUnsignImmutable(argumentTwo & 0b11111);
        cpu.writeReg(result, argumentOneReg.shiftLeft(argumentTwoReg).shiftLeft(wordShift).shiftRight(wordShift).getVal());
    }
}
