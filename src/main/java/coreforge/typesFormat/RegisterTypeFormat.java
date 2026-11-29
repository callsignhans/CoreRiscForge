package coreforge.typesFormat;

import coreforge.KernelCommand;
import coreforge.Register;

import java.util.List;

/**
 * Decodes RISC-V R-type opcodes and register operands.
 *
 * @param <T> register implementation used by the kernel
 */
public class RegisterTypeFormat<T extends Register<T>> extends TypeCommandFormat<T> {
    /**
     * Registers commands for the given R-type base opcode.
     *
     * @param opcode      seven-bit base opcode to register
     * @param kernel      kernel that provides access to registers and memory
     * @param subPackages instruction package names relative to {@code coreforge.commands}
     * @throws IllegalArgumentException if instruction registration finds a conflict or an
     *                                  incompatible constructor
     */
    public RegisterTypeFormat(int opcode, KernelCommand<T> kernel, List<String> subPackages) {
        super(opcode, kernel, subPackages);
    }

    @Override
    protected int getOpcodeFromCommand(byte[] command) {
        int cmd = toInt(command);

        int funct7 = getNbits(cmd >>> 25, 7);
        int funct3 = getNbits(cmd >>> 12, 3);
        int opcode = getNbits(cmd, 7);

        return (funct7 << 10) | (funct3 << 7) | opcode;
    }

    @Override
    protected int getCountArg() {
        return 3;
    }

    @Override
    protected void getArgs(int[] outputArray, byte[] command) {
        int cmd = toInt(command);

        outputArray[0] = getNbits(cmd >>> 7, 5);  // rd
        outputArray[1] = getNbits(cmd >>> 15, 5); // rs1
        outputArray[2] = getNbits(cmd >>> 20, 5); // rs2
    }

    @Override
    protected int getCountBitInOpcode() {
        return 17;
    }
}
