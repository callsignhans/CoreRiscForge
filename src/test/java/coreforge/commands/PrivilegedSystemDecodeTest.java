package coreforge.commands;

import coreforge.commands.RV32I.EcallCommand;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertFalse;

class PrivilegedSystemDecodeTest extends DecoderFixtures {
    // Декодер SYSTEM выбирает обработчик по opcode и funct3. Поле в битах 31–20,
    // которое отличает MRET (0x302) и WFI (0x105) от ECALL (0), в выборе не участвует.
    @ParameterizedTest(name = "{0} must not decode as ECALL")
    @CsvSource({"MRET, 30200073", "WFI, 10500073"})
    void distinguishesPrivilegedSystemInstructions(String mnemonic, String encoding) {
        Command<?> command;
        try {
            command = rv32Decoder.parse(instructionBytes(encoding));
        } catch (IllegalArgumentException unsupportedInstruction) {
            return;
        }
        assertFalse(command instanceof EcallCommand, mnemonic + " decoded as ECALL");
    }
}
