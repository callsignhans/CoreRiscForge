package coreforge;

import static coreforge.KernelFixtures.PC;
import static coreforge.KernelFixtures.START;
import static coreforge.KernelFixtures.cpuWithInstruction;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class MisalignedJalTargetTest {
  /**
   * Tests that a JAL instruction with an unaligned target (offset +2) throws an exception before
   * writing the link address, and that the program counter is restored to the start.
   */
  @Test
  void faultsOnTheJumpBeforeWritingItsLink() {
    Kernel32 cpu = cpuWithInstruction("002002EF"); // jal x5, +2
    cpu.writeReg(5, new Register32(0x55));

    assertThrows(IllegalArgumentException.class, cpu::step);

    assertEquals(START, cpu.readReg(PC).value);
    assertEquals(0x55, cpu.readReg(5).value);
  }
}
