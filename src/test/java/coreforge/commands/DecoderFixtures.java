package coreforge.commands;

import coreforge.Decoder;
import coreforge.Kernel32;
import coreforge.Register32;
import java.nio.ByteBuffer;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

abstract class DecoderFixtures {
    static final List<String> RV32I = List.of("RV32I");
    static final List<String> RV64I = List.of("RV64I");
    static final List<String> RV64_PACKAGES = List.of("RV32I", "RV64I");

    final Decoder<Register32> rv32Decoder = new Decoder<>(new Kernel32(), RV32I);

    static void assertDecoded(Command<?> command, String commandClass,
                              Integer first, Integer second, Integer third) {
        assertEquals(commandClass, command.getClass().getSimpleName());
        if (first == null) {
            return;
        }
        if (third == null) {
            var operands = assertInstanceOf(TwoArgumentCommand.class, command);
            assertEquals(first.intValue(), operands.result, "first operand");
            assertEquals(second.intValue(), operands.argument, "second operand");
        } else {
            var operands = assertInstanceOf(ThreeArgumentCommand.class, command);
            assertEquals(first.intValue(), operands.result, "first operand");
            assertEquals(second.intValue(), operands.argumentOne, "second operand");
            assertEquals(third.intValue(), operands.argumentTwo, "third operand");
        }
    }

    static byte[] instructionBytes(String encoding) {
        return ByteBuffer.allocate(Integer.BYTES).putInt(Integer.parseUnsignedInt(encoding, 16)).array();
    }
}
