package coreforge.commands;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertThrows;

class RejectsRv64ShiftInRv32DecoderTest extends DecoderFixtures {
    // Декодер выбирает сдвиг по opcode и funct3, но не проверяет шестой бит величины сдвига.
    // Поэтому в режиме RV32I он принимает сдвиг на 32, хотя поле величины сдвига содержит только пять бит.
    @ParameterizedTest(name = "{0} with shamt 32 is unavailable in RV32I")
    @CsvSource({"SLLI, 02031293", "SRLI, 02035293", "SRAI, 42035293"})
    void rejectsSixBitShiftAmount(String mnemonic, String encoding) {
        assertThrows(IllegalArgumentException.class, () -> rv32Decoder.parse(instructionBytes(encoding)));
    }
}
