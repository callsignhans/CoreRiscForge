package coreforge;

final class KernelFixtures {
    static final int PC = KernelCommand.REGISTER_COUNT - 1;

    static final int START = 0x40;
    static final int DATA = 0x100;

    static void writeProgram(Kernel32 cpu, int startAddress, int... program) {
        for (int i = 0; i < program.length; i++) {
            cpu.writeRamInt(new Register32(startAddress + i * Integer.BYTES), program[i]);
        }
    }

    static Kernel32 cpuWithInstruction(String encoding) {
        return cpuWithInstructionAt(START, encoding);
    }

    static Kernel32 cpuWithInstructionAt(int pc, String encoding) {
        Kernel32 cpu = new Kernel32();
        cpu.writeReg(PC, new Register32(pc));
        cpu.writeRamInt(new Register32(pc), Integer.parseUnsignedInt(encoding, 16));
        return cpu;
    }
}
