package coreforge.commands;

import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertThrows;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RejectsWrongInstructionLengthTest extends DecoderFixtures {
    @ParameterizedTest(name = "rejects an instruction with {0} bytes")
    @ValueSource(ints = {0, 3, 5})
    void rejectsWrongInstructionLength(int length) {
        assertThrows(IllegalArgumentException.class, () -> rv32Decoder.parse(new byte[length]));
    }
}
