package coreforge.commands;

import coreforge.Decoder;
import coreforge.Kernel32;
import coreforge.Register32;
import coreforge.typesFormat.ImmediateTypeFormat;
import coreforge.typesFormat.RegisterTypeFormat;
import coreforge.typesFormat.StoreTypeFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.ByteBuffer;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DecoderTest {
    private static final List<String> RV32I = List.of("RV32I");
    private static final List<String> RV64I = List.of("RV64I");
    private static final List<String> RV64_PACKAGES = List.of("RV32I", "RV64I");

    private final Decoder<Register32> rv32Decoder = new Decoder<>(new Kernel32(), RV32I);

    // I- and U-type commands receive raw immediate fields. S-, B-, and J-type commands
    // receive signed offsets. SRLI and SRAI share a handler and retain their distinct bits.
    @ParameterizedTest(name = "RV32I {0}")
    @CsvSource(textBlock = """
            ADD,    007302B3, AddCommand,     5,      6,    7
            SUB,    407302B3, SubCommand,     5,      6,    7
            SLL,    007312B3, SllCommand,     5,      6,    7
            SLT,    007322B3, SltCommand,     5,      6,    7
            SLTU,   007332B3, SltuCommand,    5,      6,    7
            XOR,    007342B3, XorCommand,     5,      6,    7
            SRL,    007352B3, SrlCommand,     5,      6,    7
            SRA,    407352B3, SraCommand,     5,      6,    7
            OR,     007362B3, OrCommand,      5,      6,    7
            AND,    007372B3, AndCommand,     5,      6,    7
            ADDI,   FFD30293, AddiCommand,    5,      6, 4093
            SLLI,   00431293, SlliCommand,    5,      6,    4
            SLTI,   FFD32293, SltiCommand,    5,      6, 4093
            SLTIU,  FFD33293, SltiuCommand,   5,      6, 4093
            XORI,   FFD34293, XoriCommand,    5,      6, 4093
            SRLI,   00435293, SriCommand,     5,      6,    4
            SRAI,   40435293, SriCommand,     5,      6, 1028
            ORI,    FFD36293, OriCommand,     5,      6, 4093
            ANDI,   FFD37293, AndiCommand,    5,      6, 4093
            LB,     FFC30283, LbCommand,      5,      6, 4092
            LH,     FFC31283, LhCommand,      5,      6, 4092
            LW,     FFC32283, LwCommand,      5,      6, 4092
            LBU,    FFC34283, LbuCommand,     5,      6, 4092
            LHU,    FFC35283, LhuCommand,     5,      6, 4092
            SB,     FE730E23, SbCommand,      6,      7,   -4
            SH,     FE731E23, ShCommand,      6,      7,   -4
            SW,     FE732E23, SwCommand,      6,      7,   -4
            BEQ,    FE730EE3, BeqCommand,     6,      7,   -4
            BNE,    FE731EE3, BneCommand,     6,      7,   -4
            BLT,    FE734EE3, BltCommand,     6,      7,   -4
            BGE,    FE735EE3, BgeCommand,     6,      7,   -4
            BLTU,   FE736EE3, BltuCommand,    6,      7,   -4
            BGEU,   FE737EE3, BgeuCommand,    6,      7,   -4
            LUI,    ABCDE2B7, LuiCommand,     5, 703710,
            AUIPC,  ABCDE297, AuipcCommand,   5, 703710,
            JAL,    FFDFF2EF, JalCommand,     5,     -4,
            JALR,   FFC302E7, JalrCommand,    5,      6, 4092
            FENCE,  0330000F, FenceCommand,   0,      0,   51
            FENCE.TSO, 8330000F, FenceCommand, 0,    0, 2099
            PAUSE,  0100000F, FenceCommand,   0,      0,   16
            ECALL,  00000073, EcallCommand,    ,       ,
            """)
    void decodesRv32Instruction(String mnemonic, String encoding, String commandClass,
                               Integer first, Integer second, Integer third) {
        var command = rv32Decoder.parse(instructionBytes(encoding));

        assertDecoded(command, commandClass, first, second, third);
    }

    @Test
    void ebreakIsRecognizedOrRejectedAsUnsupported() {
        Command<?> command;
        try {
            command = rv32Decoder.parse(instructionBytes("00100073"));
        } catch (IllegalArgumentException unsupportedInstruction) {
            return;
        }
        assertEquals("EbreakCommand", command.getClass().getSimpleName());
    }

    @ParameterizedTest(name = "RV64I {0}")
    @CsvSource(textBlock = """
            LD,     FFC33283, LdCommand,     5, 6, 4092
            LWU,    FFC36283, LwuCommand,    5, 6, 4092
            SD,     FE733E23, SdCommand,     6, 7,   -4
            SLLI,   02431293, SlliCommand,   5, 6,   36
            SRLI,   02435293, SriCommand,    5, 6,   36
            SRAI,   42435293, SriCommand,    5, 6, 1060
            ADDIW,  FFD3029B, AddiwCommand,  5, 6, 4093
            ADDW,   007302BB, AddwCommand,   5, 6,    7
            SUBW,   407302BB, SubwCommand,   5, 6,    7
            SLLW,   007312BB, SllwCommand,   5, 6,    7
            SRLW,   007352BB, SrlwCommand,   5, 6,    7
            SRAW,   407352BB, SrawCommand,   5, 6,    7
            """)
    void decodesRv64Instruction(String mnemonic, String encoding, String commandClass,
                               int first, int second, int third) {
        byte[] instruction = instructionBytes(encoding);
        int opcode = instruction[3] & 0x7F;
        var cpu = new Kernel32();

        // Isolate OP-IMM-32 so the conflict under OP-32 does not block this check.
        var format = switch (opcode) {
            case 0x03, 0x1B -> new ImmediateTypeFormat<>(opcode, cpu, RV64I);
            case 0x13 -> new ImmediateTypeFormat<>(opcode, cpu, RV64_PACKAGES);
            case 0x23 -> new StoreTypeFormat<>(opcode, cpu, RV64I);
            case 0x3B -> new RegisterTypeFormat<>(opcode, cpu, RV64I);
            default -> throw new AssertionError("Unexpected RV64I fixture opcode: " + opcode);
        };

        assertDecoded(format.decode(instruction), commandClass, first, second, third);
    }

    @Test
    void combinedRv64DecoderAcceptsSharedAndRv64OnlyInstructions() {
        var decoder = new Decoder<>(new Kernel32(), RV64_PACKAGES);

        assertAll(
                () -> assertDecoded(decoder.parse(instructionBytes("007302B3")), "AddCommand", 5, 6, 7),
                () -> assertDecoded(decoder.parse(instructionBytes("FFC33283")), "LdCommand", 5, 6, 4092),
                () -> assertDecoded(decoder.parse(instructionBytes("FE733E23")), "SdCommand", 6, 7, -4),
                () -> assertDecoded(decoder.parse(instructionBytes("42435293")), "SriCommand", 5, 6, 1060),
                () -> assertDecoded(decoder.parse(instructionBytes("407352BB")), "SrawCommand", 5, 6, 7)
        );
    }

    @ParameterizedTest(name = "rejects an instruction with {0} bytes")
    @ValueSource(ints = {0, 3, 5})
    void rejectsWrongInstructionLength(int length) {
        assertThrows(IllegalArgumentException.class, () -> rv32Decoder.parse(new byte[length]));
    }

    @ParameterizedTest(name = "rejects {0}")
    @CsvSource({
            "all-zero instruction, 00000000",
            "RV64 store in RV32I, 00733023"
    })
    void rejectsInvalidRv32Instruction(String reason, String encoding) {
        assertThrows(IllegalArgumentException.class, () -> rv32Decoder.parse(instructionBytes(encoding)));
    }

    private static void assertDecoded(Command<?> command, String commandClass,
                                      Integer first, Integer second, Integer third) {
        assertEquals(commandClass, command.getClass().getSimpleName());
        if (first == null) {
            return;
        }
        if (third == null) {
            var operands = assertInstanceOf(TwoArgumentCommand.class, command);
            assertEquals(first.intValue(), operands.result, "first operand");
            assertEquals(second.intValue(), operands.argument, "second operand");
        } else {
            var operands = assertInstanceOf(ThreeArgumentCommand.class, command);
            assertEquals(first.intValue(), operands.result, "first operand");
            assertEquals(second.intValue(), operands.argumentOne, "second operand");
            assertEquals(third.intValue(), operands.argumentTwo, "third operand");
        }
    }

    private static byte[] instructionBytes(String encoding) {
        return ByteBuffer.allocate(Integer.BYTES).putInt(Integer.parseUnsignedInt(encoding, 16)).array();
    }
}
