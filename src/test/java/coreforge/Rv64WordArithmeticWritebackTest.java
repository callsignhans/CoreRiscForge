package coreforge;

import java.nio.ByteBuffer;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class Rv64WordArithmeticWritebackTest {
    // У ADDW, SUBW и ADDIW пустой метод startAction(). После декодирования ни одна команда
    // не записывает результат в x5, поэтому там остаётся исходное значение 99.
    @ParameterizedTest(name = "{0} writes its result to x5")
    @CsvSource({"ADDW, 007302BB, 10", "SUBW, 407302BB, 4", "ADDIW, 0033029B, 10"})
    void writesWordResult(String mnemonic, String encoding, int expected) {
        // Small positive inputs and results fit both the RV32 fixture and RV64 registers.
        Kernel32 cpu = new Kernel32();
        var decoder = new Decoder<>(cpu, List.of("RV32I", "RV64I"));
        cpu.writeReg(5, new Register32(99));
        cpu.writeReg(6, new Register32(7));
        cpu.writeReg(7, new Register32(3));
        var bytes = ByteBuffer.allocate(Integer.BYTES).putInt(Integer.parseUnsignedInt(encoding, 16)).array();

        var command = decoder.parse(bytes);
        command.startPrecondition();
        command.startAction();

        assertEquals(expected, cpu.readReg(5).value);
    }
}
