package coreforge;

import static coreforge.Rv64Fixtures.cpuWithInstruction;
import static org.junit.jupiter.api.Assertions.assertThrows;

import coreforge.Rv64Fixtures.FakeKernel64;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class Rv64InvalidEncodingTest {
  @ParameterizedTest(name = "rejects {0} ({1})")
  @CsvSource(
      textBlock =
          """
          SRLI with reserved upper bits,  20435293
          SRLI with reserved bit 26,      04035293
          SRLIW with shamt 32,            0203529B
          SRAIW with shamt 32,            4203529B
          """)
  void rejectsInvalidShiftUpperBitsInRightShifts(String reason, String encoding) {
    FakeKernel64 cpu = cpuWithInstruction(encoding);

    assertThrows(IllegalArgumentException.class, cpu::step);
  }

  // RV64I SlliCommand и SlliwCommand не проверяют старшие биты поля immediate
  // (биты 31..26 для SLLI и биты 31..25 для SLLIW) перед маскированием величины сдвига.
  @ParameterizedTest(name = "rejects {0} ({1})")
  @CsvSource(
      textBlock =
          """
          SLLI with reserved bit 26,  04031293
          SLLIW with shamt 32,        0203129B
          """)
  void rejectsInvalidShiftUpperBitsInLeftShifts(String reason, String encoding) {
    FakeKernel64 cpu = cpuWithInstruction(encoding);

    assertThrows(IllegalArgumentException.class, cpu::step);
  }
}
