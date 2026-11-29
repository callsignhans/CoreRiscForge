package coreforge.typesFormat;

import coreforge.KernelCommand;
import coreforge.Register;

import java.util.List;

/**
 * Registers RISC-V S-type commands. Opcode and operand extraction are still stubs.
 *
 * @param <T> register implementation used by the kernel
 */
public class StoreTypeFormat<T extends Register<T>> extends TypeCommandFormat<T> {

    /**
     * Registers commands for the given S-type base opcode.
     *
     * @param opcode      seven-bit base opcode to register
     * @param cpu         kernel that provides access to registers and memory
     * @param subPackages instruction package names relative to {@code coreforge.commands}
     * @throws IllegalArgumentException if instruction registration finds a conflict or an
     *                                  incompatible constructor
     */
    public StoreTypeFormat(int opcode, KernelCommand<T> cpu, List<String> subPackages) {
        super(opcode, cpu, subPackages);
    }

    @Override
    protected int getOpcodeFromCommand(byte[] command) {
        int cmd = toInt(command);

        int funct3 = getNbits(cmd >> 12, 3);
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

        int rs1 = getNbits(cmd >>> 15, 5);
        int rs2 = getNbits(cmd >>> 20, 5);

        int imm11_5 = getNbits(cmd >>> 25, 7);
        int imm4_0 = getNbits(cmd >>> 7, 5);
        int imm = (imm11_5 << 5) | imm4_0;
        imm = (imm << 20) >> 20;

        outputArray[0] = rs1;
        outputArray[1] = rs2;
        outputArray[2] = imm;
    }

    @Override
    protected int getCountBitInOpcode() {
        return 10;
    }
}
