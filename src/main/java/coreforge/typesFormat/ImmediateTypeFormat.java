package coreforge.typesFormat;

import java.util.List;
import coreforge.KernelCommand;
import coreforge.Register;

/**
 * Registers RISC-V I-type commands. Opcode and operand extraction are still
 * stubs.
 *
 * @param <T> register implementation used by the kernel
 */
public class ImmediateTypeFormat<T extends Register<T>> extends TypeCommandFormat<T> {

    /**
     * Registers commands for the given I-type base opcode.
     *
     * @param opcode      seven-bit base opcode to register
     * @param cpu         kernel that provides access to registers and memory
     * @param subPackages instruction package names relative to
     *                    {@code coreforge.commands}
     * @throws IllegalArgumentException if instruction registration finds a conflict
     *                                  or an
     *                                  incompatible constructor
     */
    public ImmediateTypeFormat(int opcode, KernelCommand<T> cpu, List<String> subPackages) {
        super(opcode, cpu, subPackages);
    }

    @Override
    protected int getOpcodeFromCommand(byte[] command) {
        int cmd = toInt(command);

        int funct3 = getNbits(cmd >>> 12, 3);
        int opcode = getNbits(cmd, 7);

        return (funct3 << 7) | opcode;
    }

    @Override
    protected int getCountArg() {
        return 3;
    }

    @Override
    protected void getArgs(int[] outputArray, byte[] command) {
        int cmd = toInt(command);

        outputArray[0] = getNbits(cmd >>> 7, 5); // rd
        outputArray[1] = getNbits(cmd >>> 15, 5); // rs1
        outputArray[2] = getNbits(cmd >>> 20, 12); // imm
    }

    @Override
    protected int getCountBitInOpcode() {
        return 10;
    }
}
