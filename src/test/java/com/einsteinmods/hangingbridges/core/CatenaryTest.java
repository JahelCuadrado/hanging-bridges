package com.einsteinmods.hangingbridges.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CatenaryTest {
  private static final double TOLERANCE = 1.0e-6;
  private static final int CHORD_SAMPLES = 2000;

  @Test
  void passesThroughBothEnds() {
    Catenary rope = Catenary.through(20, 5, 3);
    assertEquals(0.0, rope.heightAt(0), TOLERANCE);
    assertEquals(5.0, rope.heightAt(20), TOLERANCE);
  }

  @Test
  void zeroSagIsTheStraightLine() {
    Catenary rope = Catenary.through(10, -4, 0);
    assertEquals(-2.0, rope.heightAt(5), TOLERANCE);
    assertEquals(10.0, rope.lowestPointX(), TOLERANCE);
  }

  @Test
  void levelEndsHangSymmetricallyWithTheLowestPointInTheMiddle() {
    Catenary rope = Catenary.through(24, 0, 4);
    assertEquals(12.0, rope.lowestPointX(), TOLERANCE);
    assertEquals(-4.0, rope.lowestHeight(), TOLERANCE);
    for (int x = 0; x <= 24; x++) {
      assertEquals(rope.heightAt(x), rope.heightAt(24 - x), TOLERANCE);
    }
  }

  @Test
  void lowestPointMovesTowardTheLowerEnd() {
    assertTrue(Catenary.through(24, 3, 4).lowestPointX() < 12.0);
    assertTrue(Catenary.through(24, -3, 4).lowestPointX() > 12.0);
  }

  @Test
  void largestGapBelowTheChordIsTheRequestedSag() {
    for (int span = 2; span <= EndsCheck.MAX_SPAN; span += 7) {
      for (int heightDifference = -64; heightDifference <= 64; heightDifference += 16) {
        for (double sag = 0.5; sag <= 32; sag *= 2) {
          Catenary rope = Catenary.through(span, heightDifference, sag);
          assertEquals(
              sag,
              largestGapBelowChord(rope),
              sag * 1.0e-3,
              "span " + span + ", height " + heightDifference + ", sag " + sag);
        }
      }
    }
  }

  @Test
  void rejectsInvalidInput() {
    assertThrows(IllegalArgumentException.class, () -> Catenary.through(0, 0, 1));
    assertThrows(IllegalArgumentException.class, () -> Catenary.through(10, 0, -1));
    assertThrows(IllegalArgumentException.class, () -> Catenary.through(10, Double.NaN, 1));
  }

  private static double largestGapBelowChord(Catenary rope) {
    double largest = 0.0;
    for (int sample = 0; sample <= CHORD_SAMPLES; sample++) {
      double x = rope.span() * sample / CHORD_SAMPLES;
      double chord = rope.heightDifference() * x / rope.span();
      largest = Math.max(largest, chord - rope.heightAt(x));
    }
    return largest;
  }
}
