package coreforge.commands;

import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RejectsRv64ShiftInRv32DecoderTest extends DecoderFixtures {
  // Декодер выбирает сдвиг по opcode и funct3, а старшие биты величины сдвига проверяются
  // в startPrecondition(). Поэтому в режиме RV32I декодирование проходит, а предусловие
  // отклоняет сдвиг на 32, так как поле величины сдвига содержит только пять бит.
  @ParameterizedTest(name = "{0} with shamt 32 is unavailable in RV32I")
  @CsvSource({"SLLI, 02031293", "SRLI, 02035293", "SRAI, 42035293"})
  void rejectsSixBitShiftAmount(String mnemonic, String encoding) {
    var command = rv32Decoder.parse(instructionBytes(encoding));
    assertThrows(IllegalArgumentException.class, command::startPrecondition);
  }
}
