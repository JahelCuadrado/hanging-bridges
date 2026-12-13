package com.einsteinmods.hangingbridges.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SaggingCurveTest {
  private static final double TOLERANCE = 1.0e-9;

  @Test
  void passesThroughBothEndsAndTheChosenBottom() {
    SaggingCurve deck = new SaggingCurve(20, 3, 7, 2);
    assertEquals(0.0, deck.heightAt(0), TOLERANCE);
    assertEquals(3.0, deck.heightAt(20), TOLERANCE);
    assertEquals(-2.0, deck.heightAt(7), TOLERANCE);
    assertEquals(-2.0, deck.bottomHeight(), TOLERANCE);
  }

  @Test
  void depthIsMeasuredBelowTheLowerEnd() {
    assertEquals(-6.0, new SaggingCurve(20, -4, 10, 2).bottomHeight(), TOLERANCE);
  }

  @Test
  void bottomIsTheLowestPointAndEachSideRisesToItsEnd() {
    SaggingCurve deck = new SaggingCurve(30, -5, 22, 3);
    for (double x = 0; x < 22; x += 0.5) {
      assertTrue(deck.heightAt(x) >= deck.heightAt(x + 0.5) - TOLERANCE, "falls toward bottom");
    }
    for (double x = 22; x < 30; x += 0.5) {
      assertTrue(deck.heightAt(x + 0.5) >= deck.heightAt(x) - TOLERANCE, "rises after bottom");
    }
  }

  @Test
  void joinsWithoutAKinkAtTheBottom() {
    SaggingCurve deck = new SaggingCurve(20, 0, 6, 3);
    double step = 1.0e-6;
    double slopeBefore = (deck.heightAt(6) - deck.heightAt(6 - step)) / step;
    double slopeAfter = (deck.heightAt(6 + step) - deck.heightAt(6)) / step;
    assertEquals(0.0, slopeBefore, 1.0e-4);
    assertEquals(0.0, slopeAfter, 1.0e-4);
  }

  @Test
  void rejectsABottomOutsideTheSpanOrAboveTheLowerEnd() {
    assertThrows(IllegalArgumentException.class, () -> new SaggingCurve(10, 0, 0, 1));
    assertThrows(IllegalArgumentException.class, () -> new SaggingCurve(10, 0, 10, 1));
    assertThrows(IllegalArgumentException.class, () -> new SaggingCurve(10, 0, 5, -1));
  }

  @Test
  void shallowSidesStayHalfParabolas() {
    SaggingCurve deck = new SaggingCurve(24, 0, 12, 2);
    assertEquals(-2.0 + 2.0 * 0.25, deck.heightAt(6), TOLERANCE);
  }

  @Test
  void deepSidesClimbNoSteeperThanAHalfBlockPerBlockAndKeepACurvedBottom() {
    SaggingCurve deck = new SaggingCurve(24, 0, 12, 5);
    for (int x = 0; x < 24; x++) {
      double step = Math.abs(deck.heightAt(x + 1) - deck.heightAt(x));
      assertTrue(step <= SaggingCurve.WALKABLE_SLOPE + TOLERANCE, "step at " + x + ": " + step);
    }
    assertEquals(SaggingCurve.WALKABLE_SLOPE, deck.heightAt(1) - deck.heightAt(2), TOLERANCE);
    assertTrue(deck.heightAt(11) - deck.heightAt(12) < SaggingCurve.WALKABLE_SLOPE / 2);
  }
}
