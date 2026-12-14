package org;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;

class MainSmokeTest {
  @Test
  void constructsAndRunsMain() {
    assertNotNull(new Main());
    assertDoesNotThrow(() -> Main.main(new String[0]));
  }
}
