package com.einsteinmods.hangingbridges.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class EndsCheckTest {
  @Test
  void acceptsEndsAlongOneAxisInEitherDirection() {
    assertEquals(EndsCheck.VALID, EndsCheck.of(10, 3, 0));
    assertEquals(EndsCheck.VALID, EndsCheck.of(0, -3, -10));
  }

  @Test
  void rejectsEndsThatCannotHoldADeck() {
    assertEquals(EndsCheck.SAME_COLUMN, EndsCheck.of(0, 5, 0));
    assertEquals(EndsCheck.TOO_SHORT, EndsCheck.of(1, 0, 0));
    assertEquals(EndsCheck.TOO_SHORT, EndsCheck.of(1, 0, -1));
    assertEquals(EndsCheck.TOO_LONG, EndsCheck.of(0, 0, EndsCheck.MAX_SPAN + 1));
    assertEquals(EndsCheck.TOO_STEEP, EndsCheck.of(20, EndsCheck.MAX_HEIGHT_DIFFERENCE + 1, 0));
  }

  @Test
  void acceptsDiagonalEndsAtAnyAngle() {
    assertEquals(EndsCheck.VALID, EndsCheck.of(4, 0, 1));
    assertEquals(EndsCheck.VALID, EndsCheck.of(-7, 2, 7));
    assertEquals(EndsCheck.VALID, EndsCheck.of(2, 0, -2));
  }

  @Test
  void lengthIsMeasuredStraightAcross() {
    // 90^2 + 90^2 = 16200 < 128^2 = 16384; 91^2 + 91^2 = 16562 > it.
    assertEquals(EndsCheck.VALID, EndsCheck.of(90, 0, 90));
    assertEquals(EndsCheck.TOO_LONG, EndsCheck.of(91, 0, -91));
    assertEquals(EndsCheck.VALID, EndsCheck.of(EndsCheck.MAX_SPAN, 0, 0));
    assertEquals(EndsCheck.TOO_LONG, EndsCheck.of(EndsCheck.MAX_SPAN, 0, 1));
  }

  @Test
  void limitsAreInclusive() {
    assertEquals(EndsCheck.VALID, EndsCheck.of(EndsCheck.MIN_SPAN, 0, 0));
    assertEquals(
        EndsCheck.VALID, EndsCheck.of(0, -EndsCheck.MAX_HEIGHT_DIFFERENCE, EndsCheck.MAX_SPAN));
  }
}
