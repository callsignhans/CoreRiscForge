package coreforge;

import coreforge.commands.RV32I.JalrCommand;
import org.junit.jupiter.api.Test;

import static coreforge.KernelFixtures.PC;
import static org.junit.jupiter.api.Assertions.assertEquals;

class JalrClearsTargetLowBitTest {
    // JALR сбрасывает младший бит смещения до сложения. При нулевом смещении
    // младший бит базы 0x101 сохраняется, хотя адрес перехода должен быть 0x100.
    @Test
    void clearsOddBaseWithZeroDisplacement() {
        Kernel32 cpu = new Kernel32();
        cpu.writeReg(PC, new Register32(0x40));
        cpu.writeReg(6, new Register32(0x101));
        var command = new JalrCommand<>(cpu);
        command.setValue(new int[]{5, 6, 0});

        command.startPrecondition();
        command.startAction();

        assertEquals(0x44, cpu.readReg(5).value);
        assertEquals(0x100, cpu.readReg(PC).value);
    }
}
