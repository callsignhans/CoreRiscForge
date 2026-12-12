package coreforge.commands;

import coreforge.Decoder;
import coreforge.Kernel32;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import static org.junit.jupiter.api.Assertions.assertAll;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CombinedRv64DecoderAcceptsSharedAndRv64OnlyInstructionsTest extends DecoderFixtures {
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
}
