package coreforge.commands;

import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertThrows;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RejectsInvalidRv32InstructionTest extends DecoderFixtures {
    // Для нулевого слова отсутствует декодер формата, а для SD в RV32I — обработчик команды.
    // В обоих случаях вызов метода у null приводит к NullPointerException вместо ожидаемого IllegalArgumentException.
    @ParameterizedTest(name = "rejects {0}")
    @CsvSource({
            "all-zero instruction, 00000000",
            "RV64 store in RV32I, 00733023"
    })
    void rejectsInvalidRv32Instruction(String reason, String encoding) {
        assertThrows(IllegalArgumentException.class, () -> rv32Decoder.parse(instructionBytes(encoding)));
    }
}
