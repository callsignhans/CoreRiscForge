package coreforge.commands;

import coreforge.Decoder;
import coreforge.Kernel32;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class Rv64WordShiftDecodeTest extends DecoderFixtures {
    // Классы SlliwCommand и SriwCommand не наследуют Command, поэтому поиск обработчиков их пропускает.
    // Для всех трёх кодировок таблица возвращает null, у которого декодер вызывает setValue().
    @ParameterizedTest(name = "{0} x5, x6, 31")
    @CsvSource({"SLLIW, 01F3129B, SlliwCommand, 31",
                "SRLIW, 01F3529B, SriwCommand, 31",
                "SRAIW, 41F3529B, SriwCommand, 1055"})
    void decodesWordShift(String mnemonic, String encoding, String handler, int immediate) {
        var decoder = new Decoder<>(new Kernel32(), RV64_PACKAGES);

        assertDecoded(decoder.parse(instructionBytes(encoding)), handler, 5, 6, immediate);
    }
}
