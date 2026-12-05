package coreforge;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class Rv32iExecutionTest {
    private static final int PC = KernelCommand.REGISTER_COUNT - 1;
    private static final int START = 0x40;
    private static final int DATA = 0x100;

    private static Kernel32 cpuWithInstruction(String encoding) {
        Kernel32 cpu = new Kernel32();
        cpu.writeReg(PC, new Register32(START));
        cpu.writeRamInt(new Register32(START), Integer.parseUnsignedInt(encoding, 16));
        return cpu;
    }

    // Register operations use x5, x6, x7. Immediate operations use x5, x6, imm.
    @ParameterizedTest(name = "{0} with x6={2}, x7={3} produces {4}")
    @CsvSource(textBlock = """
            ADD,   007302B3, 2147483647, 1, -2147483648
            SUB,   407302B3, 3, 7, -4
            SLL,   007312B3, 3, 33, 6
            SLT,   007322B3, -1, 1, 1
            SLTU,  007332B3, -1, 1, 0
            SLTU,  007332B3, 1, -1, 1
            XOR,   007342B3, 12, 10, 6
            SRL,   007352B3, -16, 34, 1073741820
            SRA,   407352B3, -16, 34, -4
            OR,    007362B3, 12, 10, 14
            AND,   007372B3, 12, 10, 8
            ADDI,  FFD30293, 1, 0, -2
            SLLI,  00431293, 3, 0, 48
            SLTI,  FFD32293, -4, 0, 1
            SLTIU, FFD33293, 2, 0, 1
            SLTIU, FFD33293, -1, 0, 0
            XORI,  FFD34293, 5, 0, -8
            SRLI,  00435293, -16, 0, 268435455
            SRAI,  40435293, -16, 0, -1
            ORI,   FFD36293, 2, 0, -1
            ANDI,  FFD37293, 7, 0, 5
            LUI,   FFFFF2B7, 0, 0, -4096
            AUIPC, FFFFF297, 0, 0, -4032
            """)
    void writesRegister(String mnemonic, String encoding, int left, int right, int expected) {
        Kernel32 cpu = cpuWithInstruction(encoding);
        cpu.writeReg(5, new Register32(0x5555));
        cpu.writeReg(6, new Register32(left));
        cpu.writeReg(7, new Register32(right));

        cpu.step();

        assertEquals(expected, cpu.readReg(5).value);
        assertEquals(START + 4, cpu.readReg(PC).value);
    }

    // Each instruction branches backward four bytes when its condition holds.
    @ParameterizedTest(name = "{0} with x6={2}, x7={3} changes PC by {4}")
    @CsvSource(textBlock = """
            BEQ,  FE730EE3,  8,  8, -4
            BEQ,  FE730EE3,  8,  9,  4
            BNE,  FE731EE3,  8,  9, -4
            BNE,  FE731EE3,  8,  8,  4
            BLT,  FE734EE3, -1,  1, -4
            BLT,  FE734EE3,  1, -1,  4
            BGE,  FE735EE3,  8,  8, -4
            BGE,  FE735EE3, -1,  1,  4
            BLTU, FE736EE3,  1, -1, -4
            BLTU, FE736EE3, -1,  1,  4
            BGEU, FE737EE3,  8,  8, -4
            BGEU, FE737EE3, -1,  1, -4
            BGEU, FE737EE3,  1, -1,  4
            """)
    void branches(String mnemonic, String encoding, int left, int right, int expectedOffset) {
        Kernel32 cpu = cpuWithInstruction(encoding);
        cpu.writeReg(6, new Register32(left));
        cpu.writeReg(7, new Register32(right));

        cpu.step();

        assertEquals(START + expectedOffset, cpu.readReg(PC).value);
    }

    @ParameterizedTest(name = "{0} reads from x6 - 4")
    @CsvSource(textBlock = """
            LB,  FFC30283, -127
            LBU, FFC34283, 129
            LH,  FFC31283, -32639
            LHU, FFC35283, 32897
            LW,  FFC32283, 0x12348081
            """)
    void loads(String mnemonic, String encoding, int expected) {
        Kernel32 cpu = cpuWithInstruction(encoding);
        cpu.writeReg(6, new Register32(DATA + 4));
        cpu.writeRamInt(new Register32(DATA), 0x12348081);

        cpu.step();

        assertEquals(expected, cpu.readReg(5).value);
        assertEquals(START + 4, cpu.readReg(PC).value);
    }

    @ParameterizedTest(name = "{0} writes only its width at x6 - 4")
    @CsvSource(textBlock = """
            SB, FE730E23, 0x112233DD
            SH, FE731E23, 0x1122CCDD
            SW, FE732E23, 0x55BBCCDD
            """)
    void stores(String mnemonic, String encoding, int expected) {
        Kernel32 cpu = cpuWithInstruction(encoding);
        cpu.writeReg(6, new Register32(DATA + 4));
        cpu.writeReg(7, new Register32(0x55BBCCDD));
        cpu.writeRamInt(new Register32(DATA), 0x11223344);

        cpu.step();

        assertEquals(expected, cpu.readRamInt(new Register32(DATA)));
        assertEquals(START + 4, cpu.readReg(PC).value);
    }

    @ParameterizedTest(name = "{0} sets the target and saves the return address")
    @CsvSource(textBlock = """
            JAL,  FFDFF2EF, 0x3C
            JALR, FFC302E7, 0x100
            """)
    void jumps(String mnemonic, String encoding, int target) {
        Kernel32 cpu = cpuWithInstruction(encoding);
        // JALR must clear bit zero of the sum: (0x105 - 4) & ~1.
        cpu.writeReg(6, new Register32(0x105));

        cpu.step();

        assertEquals(START + 4, cpu.readReg(5).value);
        assertEquals(target, cpu.readReg(PC).value);
    }

    @ParameterizedTest(name = "{0} preserves register and RAM values")
    @CsvSource({"FENCE,0330000F", "FENCE.TSO,8330000F", "PAUSE,0100000F"})
    void fenceHasNoDataSideEffects(String mnemonic, String encoding) {
        Kernel32 cpu = cpuWithInstruction(encoding);
        cpu.writeReg(5, new Register32(7));
        cpu.writeRamInt(new Register32(DATA), 11);

        cpu.step();

        assertEquals(7, cpu.readReg(5).value);
        assertEquals(11, cpu.readRamInt(new Register32(DATA)));
        assertEquals(START + 4, cpu.readReg(PC).value);
    }

    @ParameterizedTest(name = "{0} signals a trap at the instruction PC")
    @CsvSource({"ECALL,00000073", "EBREAK,00100073"})
    void systemInstructionTraps(String mnemonic, String encoding) {
        Kernel32 cpu = cpuWithInstruction(encoding);

        assertThrows(RuntimeException.class, cpu::step);
        assertEquals(START, cpu.readReg(PC).value);
    }
}
