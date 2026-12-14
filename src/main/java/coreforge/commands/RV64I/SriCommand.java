package coreforge.commands.RV64I;

import coreforge.KernelCommand;
import coreforge.Register;
import coreforge.commands.RiscVCommand;
import coreforge.commands.ThreeArgumentCommand;
import coreforge.typesFormat.ImmediateTypeFormat;

@RiscVCommand(opcode = 0b1010010011, type = ImmediateTypeFormat.class)
public class SriCommand<T extends Register<T>> extends ThreeArgumentCommand<T> {
    public SriCommand(KernelCommand<T> cpu) {
        super(cpu);
    }

    @Override
    public void startPrecondition() {

    }

    @Override
    public void startAction() {
        var argumentOneReg = cpu.readReg(argumentOne);
        var argumentTwoReg = argumentOneReg.createFromUnsignImmutable(argumentTwo & 0b111111);
        if (((argumentTwo >>> 6) & 0b1111111) == 0) {
            cpu.writeReg(result, argumentOneReg.shiftRightUnsigned(argumentTwoReg).getVal());
        } else if (((argumentTwo >>> 6) & 0b1111111) == 0b010000) {
            cpu.writeReg(result, argumentOneReg.shiftRight(argumentTwoReg).getVal());
        } else {
            throw new IllegalArgumentException();
        }
    }
}
