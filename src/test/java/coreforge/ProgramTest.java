package coreforge;

import static java.math.BigInteger.*;
import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ProgramTest {
  @ParameterizedTest
  @ValueSource(ints = {32, 64})
  void executesCompiledProgram(int width) throws Exception {
    byte[] image = Files.readAllBytes(Path.of("examples/demo" + width + ".elf"));
    var k = Program.load(image, 128, "MAFDBC", ZERO);
    assertEquals(width, k.xlen());
    for (int i = 0; i < 30 && k.stopReason().isEmpty(); i++) k.step();
    assertEquals("EBREAK", k.stopReason());
    assertEquals(19, k.retired());
    assertEquals(valueOf(42), k.x(12));
    assertEquals(valueOf(42), k.x(13));
    assertEquals(valueOf(49), k.load(valueOf(1024), 4));
    assertEquals(valueOf(19), k.x(14));
    assertEquals(valueOf(84), k.x(15));
    assertEquals(84, Double.longBitsToDouble(k.floating(12)));
    assertEquals(0, k.fcsr());
    k.step();
    assertEquals(19, k.retired());
    for (int index :
        new int[] {5, width == 32 ? 42 : 54, width == 32 ? 52 : 64, width == 32 ? 132 : 208, 24}) {
      byte[] bad = image.clone();
      bad[index] = (byte) (index == 52 || index == 64 ? 3 : 0xff);
      assertThrows(
          IllegalArgumentException.class, () -> Program.load(bad, 32, "", ZERO), "index " + index);
    }
  }

  @Test
  void raw() {
    var base = ONE.shiftLeft(100);
    var k = Program.load(new byte[] {0x73, 0, 0, 0}, 128, "", base);
    k.step();
    assertEquals("ECALL", k.stopReason());
    assertEquals(base.add(valueOf(4)), k.x(32));
    assertThrows(IllegalArgumentException.class, () -> Program.load(new byte[0], 32, "", ZERO));
  }

  @Test
  void invalidHeaders() throws Exception {
    var image = Files.readAllBytes(Path.of("examples/demo32.elf"));
    for (int length : new int[] {4, 5, 51}) {
      var truncated = java.util.Arrays.copyOf(image, length);
      assertThrows(IllegalArgumentException.class, () -> Program.load(truncated, 32, "", ZERO));
    }
    for (int index : new int[] {4, 6, 16, 18, 20, 42, 52, 24, 123, 127}) {
      var bad = image.clone();
      bad[index] = (byte) (index == 52 ? 2 : index >= 120 ? 255 : 0);
      if (index == 24) java.util.Arrays.fill(bad, 24, 28, (byte) 0);
      if (index == 127) java.util.Arrays.fill(bad, 124, 128, (byte) 255);
      assertThrows(IllegalArgumentException.class, () -> Program.load(bad, 32, "", ZERO));
    }
    assertEquals(32, Program.load(new byte[] {1, 0}, 32, "C", ZERO).xlen());
  }
}
