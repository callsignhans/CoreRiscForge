package coreforge.commands;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import static org.junit.jupiter.api.Assertions.assertEquals;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class EbreakIsRecognizedOrRejectedAsUnsupportedTest extends DecoderFixtures {
    // У EBREAK и ECALL совпадают opcode и funct3. Декодер проверяет только эти поля
    // и пропускает единицу в бите 20, поэтому возвращает EcallCommand для EBREAK.
    @Test
    void ebreakIsRecognizedOrRejectedAsUnsupported() {
        Command<?> command;
        try {
            command = rv32Decoder.parse(instructionBytes("00100073"));
        } catch (IllegalArgumentException unsupportedInstruction) {
            return;
        }
        assertEquals("EbreakCommand", command.getClass().getSimpleName());
    }
}
