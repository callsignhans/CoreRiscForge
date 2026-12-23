package coreforge.commands.invalid;

import static org.junit.jupiter.api.Assertions.*;

import coreforge.*;
import coreforge.commands.*;
import coreforge.typesFormat.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class RegistrationTest {
  @RiscVCommand(opcode = 2049, type = ImmediateTypeFormat.class)
  public static class Oversized extends coreforge.commands.RV32I.AddiCommand<Register32> {
    public Oversized(KernelCommand<Register32> cpu) {
      super(cpu);
    }
  }

  @RiscVCommand(opcode = 2, type = ImmediateTypeFormat.class)
  public static class MissingConstructor extends coreforge.commands.RV32I.AddiCommand<Register32> {
    public MissingConstructor() {
      super(null);
    }
  }

  @Test
  void refusesMalformedPacks() {
    var k = new Kernel32();
    var bad = List.of("invalid");
    assertThrows(IllegalArgumentException.class, () -> new ImmediateTypeFormat<>(1, k, bad));
    assertThrows(IllegalArgumentException.class, () -> new ImmediateTypeFormat<>(2, k, bad));
    assertThrows(IllegalArgumentException.class, () -> new Decoder<>(k, bad));
    assertThrows(
        IllegalArgumentException.class,
        () -> new ImmediateTypeFormat<>(19, k, List.of("RV32I", "RV32I")));
    assertThrows(
        IllegalArgumentException.class, () -> new Decoder<>(k, List.of("RV32I", "conflict")));
    assertThrows(
        IllegalArgumentException.class, () -> new Decoder<>(k, List.of("conflict", "RV32I")));
  }
}
