package coreforge.typesFormat;

import java.util.List;
import coreforge.KernelCommand;
import coreforge.Register;

/**
 * Registers RISC-V J-type commands. Opcode and operand extraction are still stubs.
 *
 * @param <T> register implementation used by the kernel
 */
public class JumpTypeFormat<T extends Register<T>> extends TypeCommandFormat<T> {

    /**
     * Registers commands for the given J-type base opcode.
     *
     * @param opcode seven-bit base opcode to register
     * @param cpu kernel that provides access to registers and memory
     * @param subPackages instruction package names relative to {@code coreforge.commands}
     * @throws IllegalArgumentException if instruction registration finds a conflict or an
     *     incompatible constructor
     */
    public JumpTypeFormat(int opcode, KernelCommand<T> cpu, List<String> subPackages) {
        super(opcode, cpu, subPackages);
    }

    @Override
    protected int getOpcodeFromCommand(byte[] command) {
        return getNbits(toInt(command), 7);
    }

    @Override
    protected int getCountArg() {
        return 2;
    }

    @Override
    protected void getArgs(int[] outputArray, byte[] command) {
        int cmd = toInt(command);

        int rd = getNbits(cmd >> 7, 5);

        int imm19_12 = getNbits(cmd >>> 12, 8);
        int imm11 = getNbits(cmd >>> 20, 1);
        int imm10_1 = getNbits(cmd >>> 21, 10);
        int imm20 = getNbits(cmd >>> 31, 1);

        int imm = (imm20 << 20) | (imm19_12 << 12) | (imm11 << 11) | (imm10_1 << 1);
        imm = (imm << 11) >> 11;

        outputArray[0] = rd;
        outputArray[1] = imm;
    }

    @Override
    protected int getCountBitInOpcode() {
        return 7;
    }
}
