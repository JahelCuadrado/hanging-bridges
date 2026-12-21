package com.einsteinmods.hangingbridges.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ArchTest {
  @Test
  void unevenEndsGiveOneStraightRampFromEndToEnd() {
    int span = 60;
    for (int heightDifference = 1; heightDifference <= 30; heightDifference++) {
      for (int sign = -1; sign <= 1; sign += 2) {
        int difference = sign * heightDifference;
        DeckPlan plan = DeckPlanner.plan(span, difference, new DeckShape(8, 30), BridgeType.ARCH);
        for (int column = 0; column < plan.columnCount(); column++) {
          int distance = column + 1;
          // On the straight line between the ends (in half blocks), rounded to the nearest half.
          double line = 2.0 * difference * distance / span;
          assertTrue(Math.abs(plan.surfaceHalfHeight(column) - line) <= 0.5, plan.toString());
        }
        assertEquals(0, plan.jumpCount(), plan.toString());
      }
    }
  }

  @Test
  void levelEndsGiveAFlatDeck() {
    DeckPlan plan = DeckPlanner.plan(16, 0, new DeckShape(8, 8), BridgeType.ARCH);
    for (int column = 0; column < plan.columnCount(); column++) {
      assertEquals(0, plan.surfaceHalfHeight(column));
    }
  }

  @Test
  void crownSitsUnderTheDeckAndFeetAsDeepAsAsked() {
    DeckPlan plan = DeckPlanner.plan(20, 0, new DeckShape(10, 10), BridgeType.ARCH);
    assertTrue(plan.hasArch());
    // Crown: one and a half blocks under the walking surface.
    assertEquals(-3, plan.archBottomHalfHeight(9));
    // Next to the ends, almost the whole rise below the crown.
    assertEquals(-3 - Math.round(10 * 0.81), plan.archBottomHalfHeight(0));
    assertEquals(plan.archBottomHalfHeight(0), plan.archBottomHalfHeight(18));
  }

  @Test
  void archRisesTowardTheCrownFromBothSides() {
    DeckPlan plan = DeckPlanner.plan(24, 0, new DeckShape(16, 9), BridgeType.ARCH);
    for (int column = 1; column <= 8; column++) {
      assertTrue(
          plan.archBottomHalfHeight(column) >= plan.archBottomHalfHeight(column - 1),
          plan.toString());
    }
    for (int column = 9; column < plan.columnCount(); column++) {
      assertTrue(
          plan.archBottomHalfHeight(column) <= plan.archBottomHalfHeight(column - 1),
          plan.toString());
    }
  }

  @Test
  void fillAlwaysReachesTheDeckWithoutTopSlabs() {
    for (int heightDifference = -8; heightDifference <= 8; heightDifference++) {
      DeckPlan plan = DeckPlanner.plan(20, heightDifference, new DeckShape(0, 4), BridgeType.ARCH);
      for (int column = 0; column < plan.columnCount(); column++) {
        // The fill tops out at the piece's block: always under it, so the deck rests on it.
        assertTrue(
            plan.archBottomHalfHeight(column) <= plan.surfaceHalfHeight(column) - 3,
            plan.toString());
        assertNotEquals(PieceKind.TOP_SLAB, plan.piece(column), plan.toString());
      }
    }
  }

  @Test
  void otherTypesHaveNoArch() {
    assertFalse(DeckPlanner.plan(20, 0, new DeckShape(4, 10)).hasArch());
    assertFalse(DeckPlanner.plan(20, 0, new DeckShape(4, 10), BridgeType.HUMPBACK).hasArch());
  }

  @Test
  void walkableArchStartsCenteredAndNeverNeedsAJump() {
    for (int span = EndsCheck.MIN_SPAN; span <= 48; span++) {
      for (int heightDifference = -span / 2; heightDifference <= span / 2; heightDifference++) {
        DeckShape shape = DeckPlanner.walkableShape(span, heightDifference, BridgeType.ARCH);
        assertNotNull(shape, span + " / " + heightDifference);
        assertEquals(Math.clamp(span / 2, 1, span - 1), shape.bottomColumn());
        DeckPlan plan = DeckPlanner.plan(span, heightDifference, shape, BridgeType.ARCH);
        assertEquals(0, plan.jumpCount(), plan.toString());
      }
    }
    assertNull(DeckPlanner.walkableShape(10, 6, BridgeType.ARCH));
  }

  @Test
  void arrowsDeepenTheFeetAndMoveTheCrown() {
    PlanSession session = new PlanSession();
    session.setType(BridgeType.ARCH);
    session.markStart(0, 64, 0);
    assertEquals(EndsCheck.VALID, session.markEnd(20, 64, 0));
    DeckPlan first = session.plan();
    assertNotNull(first);
    session.adjustDepth(BridgeType.ARCH.heightSign());
    DeckPlan deeper = session.plan();
    assertNotNull(deeper);
    assertEquals(first.shape().depthHalfBlocks() + 1, deeper.shape().depthHalfBlocks());
    assertTrue(deeper.archBottomHalfHeight(0) <= first.archBottomHalfHeight(0));
    session.moveBottom(3);
    DeckPlan moved = session.plan();
    assertNotNull(moved);
    assertEquals(13, moved.shape().bottomColumn());
  }

  @Test
  void curveRaisesTheDeckWithoutMovingTheFeet() {
    PlanSession session = new PlanSession();
    session.setType(BridgeType.ARCH);
    session.markStart(0, 64, 0);
    assertEquals(EndsCheck.VALID, session.markEnd(40, 64, 0));
    DeckPlan first = session.plan();
    assertNotNull(first);
    assertEquals(Reshape.TAKEN, session.adjustDeckRise(4));
    DeckPlan curved = session.plan();
    assertNotNull(curved);
    assertEquals(first.shape().depthHalfBlocks(), curved.shape().depthHalfBlocks());
    assertEquals(4, curved.shape().deckRiseHalfBlocks());
    int crownColumn = curved.shape().bottomColumn() - 1;
    assertEquals(4, curved.surfaceHalfHeight(crownColumn), curved.toString());
    for (int column = 0; column + 1 < curved.columnCount(); column++) {
      int step = curved.surfaceHalfHeight(column + 1) - curved.surfaceHalfHeight(column);
      assertTrue(column < crownColumn ? step >= 0 : step <= 0, curved.toString());
      int archStep = curved.archBottomHalfHeight(column + 1) - curved.archBottomHalfHeight(column);
      assertTrue(column < crownColumn ? archStep >= 0 : archStep <= 0, curved.toString());
    }
    assertEquals(
        curved.surfaceHalfHeight(crownColumn) - DeckPlanner.ARCH_CROWN_HALF_BLOCKS,
        curved.archBottomHalfHeight(crownColumn));
    // The feet stay where they were: the arch under each column moves only with the deck above it.
    for (int column : new int[] {0, curved.columnCount() - 1}) {
      assertEquals(
          curved.surfaceHalfHeight(column) - first.surfaceHalfHeight(column),
          curved.archBottomHalfHeight(column) - first.archBottomHalfHeight(column),
          curved.toString());
    }
    assertEquals(0, curved.jumpCount());
  }

  @Test
  void feetMoveWithoutUndoingTheCurve() {
    PlanSession session = new PlanSession();
    session.setType(BridgeType.ARCH);
    session.markStart(0, 64, 0);
    assertEquals(EndsCheck.VALID, session.markEnd(40, 64, 0));
    DeckPlan first = session.plan();
    assertNotNull(first);
    int depth = first.shape().depthHalfBlocks();
    assertEquals(Reshape.TAKEN, session.adjustDeckRise(4));
    session.adjustDepth(2 * BridgeType.ARCH.heightSign());
    DeckPlan deeper = session.plan();
    assertNotNull(deeper);
    assertEquals(depth + 2, deeper.shape().depthHalfBlocks());
    assertEquals(4, deeper.shape().deckRiseHalfBlocks());
    for (int press = 0; press < depth + 10; press++) {
      session.adjustDepth(-BridgeType.ARCH.heightSign());
    }
    DeckPlan shallow = session.plan();
    assertNotNull(shallow);
    assertEquals(0, shallow.shape().depthHalfBlocks());
    assertEquals(4, shallow.shape().deckRiseHalfBlocks(), shallow.toString());
    assertEquals(Reshape.TAKEN, session.adjustDeckRise(-4));
    DeckPlan straight = session.plan();
    assertNotNull(straight);
    assertEquals(0, straight.shape().deckRiseHalfBlocks());
    assertEquals(0, straight.shape().depthHalfBlocks());
  }

  @Test
  void onlyAnArchCurvesItsDeck() {
    PlanSession session = new PlanSession();
    session.markStart(0, 64, 0);
    assertEquals(EndsCheck.VALID, session.markEnd(40, 64, 0));
    DeckPlan hanging = session.plan();
    assertEquals(Reshape.NO_PLAN, session.adjustDeckRise(4));
    assertEquals(hanging, session.plan());
  }

  @Test
  void movingTheCrownKeepsTheCurvedDeck() {
    PlanSession session = new PlanSession();
    session.setType(BridgeType.ARCH);
    session.markStart(0, 64, 0);
    assertEquals(EndsCheck.VALID, session.markEnd(40, 64, 0));
    DeckPlan first = session.plan();
    assertNotNull(first);
    assertEquals(Reshape.TAKEN, session.adjustDeckRise(4));
    int column = session.plan().shape().bottomColumn();
    assertEquals(Reshape.TAKEN, session.moveBottom(1));
    DeckPlan moved = session.plan();
    assertNotNull(moved);
    assertEquals(column + 1, moved.shape().bottomColumn());
    assertEquals(4, moved.shape().deckRiseHalfBlocks(), moved.toString());
  }

  @Test
  void deckCurvesUpOnlyAsFarAsItWalks() {
    PlanSession session = new PlanSession();
    session.setMaterial("minecraft:smooth_stone_slab", false);
    session.setType(BridgeType.ARCH);
    session.markStart(0, 64, 0);
    // The steepest ramp slabs walk: any curve would need a jump (or stairs, which this lacks).
    assertEquals(EndsCheck.VALID, session.markEnd(20, 74, 0));
    for (int press = 0; press < 100; press++) {
      session.adjustDeckRise(1);
    }
    DeckPlan plan = session.plan();
    assertNotNull(plan);
    assertEquals(0, plan.shape().deckRiseHalfBlocks());
    assertEquals(0, plan.jumpCount());
  }

  @Test
  void unevenEndsStillCurveUpWhereTheRampLeavesRoom() {
    PlanSession session = new PlanSession();
    session.setType(BridgeType.ARCH);
    session.markStart(0, 64, 0);
    // A ramp of a third of a half block per block leaves room for a curve of 8 half blocks.
    assertEquals(EndsCheck.VALID, session.markEnd(60, 74, 0));
    DeckPlan first = session.plan();
    assertNotNull(first);
    for (int press = 0; press < 8; press++) {
      assertEquals(Reshape.TAKEN, session.adjustDeckRise(1));
    }
    DeckPlan curved = session.plan();
    assertNotNull(curved);
    assertEquals(8, curved.shape().deckRiseHalfBlocks(), curved.toString());
    assertEquals(0, curved.jumpCount());
  }
}
