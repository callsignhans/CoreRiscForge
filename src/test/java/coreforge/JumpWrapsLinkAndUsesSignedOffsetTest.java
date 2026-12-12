package coreforge;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.cpuWithInstructionAt;
import static org.junit.jupiter.api.Assertions.assertEquals;

class JumpWrapsLinkAndUsesSignedOffsetTest {
    // Адрес возврата правильно переходит через ноль. Ошибка в адресе перехода: JAL удваивает
    // байтовое смещение, а createFromSignImmutable оставляет в нём только биты маски 21.
    @ParameterizedTest(name = "JAL at 0xFFFFFFFC with displacement {0}")
    @CsvSource(textBlock = """
            0,        000002EF, -4
            4,        004002EF, 0
            -1048576, 800002EF, -1048580
            1048572,  7FDFF2EF, 1048568
            """)
    void jumpWrapsLinkAndUsesSignedOffset(int displacement, String encoding, int expectedTarget) {
        Kernel32 cpu = cpuWithInstructionAt(-4, encoding);
        cpu.writeReg(5, new Register32(42));

        cpu.step();

        assertEquals(0, cpu.readReg(5).value, "wrapped return address");
        assertEquals(expectedTarget, cpu.readReg(PC).value, "target for offset " + displacement);
    }
}
