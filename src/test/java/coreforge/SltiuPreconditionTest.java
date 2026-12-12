package coreforge;

import coreforge.commands.RV32I.SltiuCommand;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SltiuPreconditionTest {
    // SLTIU записывает результат сравнения в startPrecondition(): x5 меняется с 99 на 1
    // ещё до вызова startAction(), который у этой команды пуст.
    @Test
    void leavesDestinationUntouchedUntilExecution() {
        Kernel32 cpu = new Kernel32();
        cpu.writeReg(5, new Register32(99));
        var command = new SltiuCommand<>(cpu);
        command.setValue(new int[]{5, 0, 4}); // sltiu x5, x0, 4

        command.startPrecondition();
        assertEquals(99, cpu.readReg(5).value, "precondition modified x5");

        command.startAction();
        assertEquals(1, cpu.readReg(5).value);
    }
}
