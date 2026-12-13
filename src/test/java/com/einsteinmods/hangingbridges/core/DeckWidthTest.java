package com.einsteinmods.hangingbridges.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class DeckWidthTest {
  @Test
  void singleIsTheMarkedLineAlone() {
    assertRows(DeckWidth.SINGLE, 0, 0);
    assertEquals(1, DeckWidth.SINGLE.blocks());
  }

  @Test
  void eachSideAddsItsOwnRows() {
    DeckWidth width = DeckWidth.SINGLE.widenedLeft(2).widenedRight(1);
    assertRows(width, -2, 1);
    assertEquals(4, width.blocks());
  }

  @Test
  void sidesNeverGoBelowZeroNorOverflow() {
    assertEquals(DeckWidth.SINGLE, DeckWidth.SINGLE.widenedLeft(-5).widenedRight(-5));
    assertEquals(new DeckWidth(1, 0), new DeckWidth(3, 0).widenedLeft(-2));
    DeckWidth huge = new DeckWidth(Integer.MAX_VALUE - 1, 0).widenedRight(1);
    assertEquals(Integer.MAX_VALUE, huge.blocks());
    assertEquals(Integer.MAX_VALUE, huge.widenedLeft(1).widenedRight(1).blocks());
  }

  @Test
  void rejectsNegativeRows() {
    assertThrows(IllegalArgumentException.class, () -> new DeckWidth(-1, 0));
    assertThrows(IllegalArgumentException.class, () -> new DeckWidth(0, -1));
  }

  private static void assertRows(DeckWidth width, int first, int last) {
    assertEquals(first, width.firstRow(), "first row of " + width);
    assertEquals(last, width.lastRow(), "last row of " + width);
  }
}
