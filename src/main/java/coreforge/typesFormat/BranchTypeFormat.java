package coreforge.typesFormat;

import coreforge.KernelCommand;
import coreforge.Register;

import java.util.List;

/**
 * Registers RISC-V B-type commands. Opcode and operand extraction are still stubs.
 *
 * @param <T> register implementation used by the kernel
 */
public class BranchTypeFormat<T extends Register<T>> extends TypeCommandFormat<T> {

    /**
     * Registers commands for the given B-type base opcode.
     *
     * @param opcode      seven-bit base opcode to register
     * @param cpu         kernel that provides access to registers and memory
     * @param subPackages instruction package names relative to {@code coreforge.commands}
     * @throws IllegalArgumentException if instruction registration finds a conflict or an
     *                                  incompatible constructor
     */
    public BranchTypeFormat(int opcode, KernelCommand<T> cpu, List<String> subPackages) {
        super(opcode, cpu, subPackages);
    }

    @Override
    protected int getOpcodeFromCommand(byte[] command) {
        int cmd = toInt(command);
        int opcode = cmd & 0b1111111;
        int funct3 = cmd & 0b111;
        return (funct3 << 7) | opcode;
    }

    @Override
    protected int getCountArg() {
        return 3;
    }

    @Override
    protected void getArgs(int[] outputArray, byte[] command) {
        int cmd = toInt(command);

        int rs1 = (cmd >> 15) & 0b11111;
        int rs2 = (cmd >> 20) & 0b11111;

        int imm12 = (cmd >> 31) & 0b1;
        int imm10_5 = (cmd >> 5) & 0b111111;
        int imm4_1 = (cmd >> 8) & 0b1111;
        int imm11 = (cmd >> 7) & 0b1;

        int imm = (imm12 << 12) | (imm11 << 11) | (imm10_5 << 5) | (imm4_1 << 1);
        imm = (imm << 19) >> 19;

        outputArray[0] = rs1;
        outputArray[1] = rs2;
        outputArray[2] = imm;
    }

    @Override
    protected int getCountBitInOpcode() {
        return 10;
    }
}
