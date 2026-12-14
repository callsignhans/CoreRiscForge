package coreforge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class Register32Test {
  @Test
  void performsUncoveredArithmeticAndBitwiseOperations() {
    Register32 left = new Register32(12);
    Register32 right = new Register32(5);

    assertEquals(60, left.multiply(right).getVal().value);
    assertEquals(2, left.divide(right).getVal().value);
    assertEquals(13, left.or(right).getVal().value);
    assertEquals(9, left.xor(right).getVal().value);
    assertEquals(-12, left.negate().getVal().value);
    assertEquals(~12, left.not().getVal().value);
  }

  @Test
  void evaluatesDefaultGreaterAndLessOrEqualComparisons() {
    Register32 low = new Register32(-3);
    Register32 high = new Register32(7);

    assertTrue(high.isGreaterRegisterhan(low));
    assertFalse(low.isGreaterRegisterhan(high));
    assertTrue(low.isLessRegisterhanOrEqual(high));
    assertTrue(low.isLessRegisterhanOrEqual(new Register32(-3)));
    assertFalse(high.isLessRegisterhanOrEqual(low));
  }
}
