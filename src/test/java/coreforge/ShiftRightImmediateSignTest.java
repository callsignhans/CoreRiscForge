package coreforge;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static coreforge.KernelFixtures.cpuWithInstruction;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ShiftRightImmediateSignTest {
    // SriCommand сдвигает 12-битное поле на 25 разрядов и всегда выбирает логический сдвиг,
    // в том числе для SRAI. В обоих случаях shiftRightUnsigned() возвращает null, и вызов getVal() падает.
    @ParameterizedTest(name = "{0} x5, x6, 31")
    @CsvSource({"SRLI, 01F35293, 1", "SRAI, 41F35293, -1"})
    void shiftsSignBitIntoBitZero(String mnemonic, String encoding, int expected) {
        Kernel32 cpu = cpuWithInstruction(encoding);
        cpu.writeReg(6, new Register32(Integer.MIN_VALUE));

        cpu.step();

        assertEquals(expected, cpu.readReg(5).value);
    }
}
