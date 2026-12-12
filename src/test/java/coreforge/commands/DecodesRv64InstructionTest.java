package coreforge.commands;

import coreforge.Kernel32;
import coreforge.typesFormat.ImmediateTypeFormat;
import coreforge.typesFormat.RegisterTypeFormat;
import coreforge.typesFormat.StoreTypeFormat;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DecodesRv64InstructionTest extends DecoderFixtures {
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
}
