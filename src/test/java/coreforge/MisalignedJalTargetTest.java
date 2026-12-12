package coreforge;

import org.junit.jupiter.api.Test;

import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.START;
import static coreforge.KernelFixtures.cpuWithInstruction;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MisalignedJalTargetTest {
    // JAL не проверяет выравнивание цели перед записью адреса возврата. Кроме того, команда
    // удваивает смещение +2 до +4, поэтому в этом примере даже следующая выборка будет выровнена.
    @Test
    void faultsOnTheJumpBeforeWritingItsLink() {
        Kernel32 cpu = cpuWithInstruction("002002EF"); // jal x5, +2
        cpu.writeReg(5, new Register32(0x55));

        assertThrows(IllegalArgumentException.class, cpu::step);

        assertEquals(START, cpu.readReg(PC).value);
        assertEquals(0x55, cpu.readReg(5).value);
    }
}
