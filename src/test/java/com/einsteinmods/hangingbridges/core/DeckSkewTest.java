package com.einsteinmods.hangingbridges.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DeckSkewTest {
  @Test
  void straightBridgeNeverDrifts() {
    for (int distance = 0; distance <= 24; distance++) {
      assertEquals(0, DeckSkew.shift(0, 24, distance));
    }
  }

  @Test
  void driftStartsAtTheFirstEndAndReachesTheSecondByTheLastColumn() {
    for (int span = EndsCheck.MIN_SPAN; span <= EndsCheck.MAX_SPAN; span++) {
      for (int lateral = -span; lateral <= span; lateral++) {
        assertEquals(0, DeckSkew.shift(lateral, span, 0));
        assertEquals(lateral, DeckSkew.shift(lateral, span, span - 1), "last column");
        assertEquals(lateral, DeckSkew.shift(lateral, span, span), "second end");
      }
    }
  }

  @Test
  void driftFollowsTheStraightLineWithinHalfARowAndNeverTurnsBack() {
    for (int span = EndsCheck.MIN_SPAN; span <= EndsCheck.MAX_SPAN; span++) {
      for (int lateral = -span; lateral <= span; lateral++) {
        int previous = 0;
        for (int distance = 1; distance < span; distance++) {
          int shift = DeckSkew.shift(lateral, span, distance);
          double line = (double) lateral * distance / (span - 1);
          assertTrue(Math.abs(shift - line) <= 0.5, span + "/" + lateral + "@" + distance);
          assertTrue(lateral >= 0 ? shift >= previous : shift <= previous, "monotonic");
          previous = shift;
        }
      }
    }
  }
}
