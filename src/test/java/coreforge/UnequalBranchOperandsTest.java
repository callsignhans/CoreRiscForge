package coreforge;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.START;
import static coreforge.KernelFixtures.cpuWithInstruction;
import static org.junit.jupiter.api.Assertions.assertEquals;

class UnequalBranchOperandsTest {
    // Register32.compareTo() всегда возвращает 0. Поэтому BEQ принимает 1 и 2 за равные
    // и зацикливается, а BNE пропускает переход и увеличивает PC на 4.
    @ParameterizedTest(name = "{0} x6, x7, 0 with unequal operands")
    @CsvSource({"BEQ, 00730063, 4", "BNE, 00731063, 0"})
    void distinguishesUnequalRegisters(String mnemonic, String encoding, int pcDelta) {
        Kernel32 cpu = cpuWithInstruction(encoding);
        cpu.writeReg(6, new Register32(1));
        cpu.writeReg(7, new Register32(2));

        // A taken branch loops in place, isolating the comparison from offset scaling.
        cpu.step();

        assertEquals(START + pcDelta, cpu.readReg(PC).value);
    }
}
