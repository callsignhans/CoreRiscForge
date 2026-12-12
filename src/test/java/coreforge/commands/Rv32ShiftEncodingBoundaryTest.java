package coreforge.commands;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class Rv32ShiftEncodingBoundaryTest extends DecoderFixtures {
    @ParameterizedTest(name = "{0} with shamt 31")
    @CsvSource({"SLLI, 01F31293, SlliCommand, 31", "SRLI, 01F35293, SriCommand, 31",
                "SRAI, 41F35293, SriCommand, 1055"})
    void decodesLargestRv32Shift(String mnemonic, String encoding, String commandClass, int immediate) {
        assertDecoded(rv32Decoder.parse(instructionBytes(encoding)), commandClass, 5, 6, immediate);
    }
}
