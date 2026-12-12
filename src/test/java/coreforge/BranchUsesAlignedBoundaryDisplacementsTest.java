package coreforge;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.cpuWithInstructionAt;
import static org.junit.jupiter.api.Assertions.assertEquals;

class BranchUsesAlignedBoundaryDisplacementsTest {
    // Comparing x0 to itself isolates target calculation from register ordering.
    // Декодер BEQ уже выдаёт смещение в байтах. Обработчик удваивает его, а Register32
    // применяет число 13 как битовую маску: смещения −4096 и +4092 превращаются в 0 и +8.
    @ParameterizedTest(name = "BEQ x0, x0 at address zero with displacement {1}")
    @CsvSource({"00000063, 0", "80000063, -4096", "7E000EE3, 4092"})
    void branchUsesAlignedBoundaryDisplacements(String encoding, int displacement) {
        Kernel32 cpu = cpuWithInstructionAt(0, encoding);

        cpu.step();

        assertEquals(displacement, cpu.readReg(PC).value);
    }
}
