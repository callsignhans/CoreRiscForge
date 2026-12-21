package coreforge.commands.conflict;

import coreforge.*;
import coreforge.commands.*;
import coreforge.typesFormat.*;

/** Same base opcode as ADDI, incompatible format. */
@RiscVCommand(opcode = 19, type = RegisterTypeFormat.class)
public class Conflict extends coreforge.commands.RV32I.AddiCommand<Register32> {
  public Conflict(KernelCommand<Register32> cpu) {
    super(cpu);
  }
}
