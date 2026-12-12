package coreforge;

import org.junit.jupiter.api.Test;

import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.writeProgram;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

class JumpWritesTheReturnAddressAndSetsThePcTest {
    // Декодер уже вернул смещение +8 байт. JAL сдвигает его влево ещё раз и прибавляет
    // к PC 16 байт: адрес возврата верен, но переход ведёт на 0x30 вместо 0x28.
    @Test
    void jumpWritesTheReturnAddressAndSetsThePc() {
        Kernel32 cpu = new Kernel32();
        cpu.writeReg(PC, new Register32(0x20));
        writeProgram(cpu, 0x20, 0x008002EF); // jal x5, +8

        cpu.step();

        assertAll(
                () -> assertEquals(0x24, cpu.readReg(5).value, "return address"),
                () -> assertEquals(0x28, cpu.readReg(PC).value, "jump target")
        );
    }
}
