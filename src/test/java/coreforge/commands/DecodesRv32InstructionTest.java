package coreforge.commands;

import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DecodesRv32InstructionTest extends DecoderFixtures {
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
}
