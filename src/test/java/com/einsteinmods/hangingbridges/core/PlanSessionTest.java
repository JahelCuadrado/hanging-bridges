package com.einsteinmods.hangingbridges.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PlanSessionTest {
  @Test
  void startThenEndPlansTheDeckWithTheDefaultShape() {
    PlanSession session = new PlanSession();
    assertEquals(EndsCheck.VALID, session.markStart(10, 64, 5));
    assertTrue(session.hasStart());
    assertNull(session.plan());

    assertEquals(EndsCheck.VALID, session.markEnd(10, 60, -19));
    DeckPlan plan = session.plan();
    assertNotNull(plan);
    assertEquals(24, plan.span());
    assertEquals(-4, plan.heightDifference());
    assertEquals(DeckPlanner.walkableShape(24, -4), plan.shape());
    assertEquals(0, session.stepX());
    assertEquals(-1, session.stepZ());
  }

  @Test
  void endNeedsAStart() {
    assertEquals(EndsCheck.NO_START, new PlanSession().markEnd(0, 64, 0));
  }

  @Test
  void endThatDoesNotFitIsNotTaken() {
    PlanSession session = new PlanSession();
    session.markStart(0, 64, 0);
    assertEquals(EndsCheck.TOO_SHORT, session.markEnd(1, 64, 1));
    assertNull(session.plan());
    assertEquals(EndsCheck.VALID, session.markEnd(5, 64, 0));
    assertNotNull(session.plan());
  }

  @Test
  void movingTheStartReplansAndDropsAnEndThatNoLongerFits() {
    PlanSession session = new PlanSession();
    session.markStart(0, 64, 0);
    session.markEnd(10, 64, 0);
    assertEquals(EndsCheck.VALID, session.markStart(-4, 66, 0));
    assertEquals(14, session.plan().span());
    assertEquals(-2, session.plan().heightDifference());

    assertEquals(EndsCheck.TOO_LONG, session.markStart(-200, 64, 3));
    assertNull(session.plan());
    assertEquals(EndsCheck.VALID, session.markStart(0, 64, 0));
    assertNull(session.plan(), "the dropped end stays dropped");
  }

  @Test
  void depthAndBottomChangeWithinTheirLimitsAndOnlyWithAPlan() {
    PlanSession session = new PlanSession();
    assertEquals(Reshape.NO_PLAN, session.adjustDepth(1));
    assertEquals(Reshape.NO_PLAN, session.moveBottom(1));
    session.markStart(0, 64, 0);
    session.markEnd(0, 64, 24);
    DeckShape initial = session.plan().shape();

    assertEquals(Reshape.TAKEN, session.adjustDepth(-1));
    assertEquals(initial.depthHalfBlocks() - 1, session.plan().shape().depthHalfBlocks());
    assertEquals(initial.bottomColumn(), session.plan().shape().bottomColumn());
    session.adjustDepth(-1000);
    assertEquals(0, session.plan().shape().depthHalfBlocks());

    assertEquals(Reshape.TAKEN, session.moveBottom(3));
    assertEquals(initial.bottomColumn() + 3, session.plan().shape().bottomColumn());
    session.moveBottom(-1000);
    assertEquals(1, session.plan().shape().bottomColumn());
    session.moveBottom(1000);
    assertEquals(23, session.plan().shape().bottomColumn());
  }

  @Test
  void deepeningStopsBeforeTheDeckNeedsAJump() {
    PlanSession session = new PlanSession();
    session.markStart(0, 64, 0);
    session.markEnd(24, 64, 0);
    DeckShape initial = session.plan().shape();
    for (int click = 0; click < DeckPlanner.MAX_DEPTH_HALF_BLOCKS; click++) {
      assertNotEquals(Reshape.NO_PLAN, session.adjustDepth(1));
      assertEquals(0, session.plan().jumpCount(), session.plan().toString());
    }
    int deepest = session.plan().shape().depthHalfBlocks();
    assertTrue(deepest >= initial.depthHalfBlocks(), session.plan().toString());
    assertTrue(deepest < DeckPlanner.MAX_DEPTH_HALF_BLOCKS, session.plan().toString());

    session.adjustDepth(1000);
    assertEquals(deepest, session.plan().shape().depthHalfBlocks(), "a jump is never taken");
  }

  @Test
  void levelDeckSinksOnlyAsFarAsItStaysCurved() {
    // A 48-block deck hangs from two 24-block halves: fully curved down to a slope of half a block
    // per block at the ends on slabs (6 blocks deep), a whole block with stairs (12 blocks).
    assertEquals(12, deepestLevelDeck(false));
    assertEquals(24, deepestLevelDeck(true));
  }

  @Test
  void reshapingNeverTurnsTheDeckIntoStraightRamps() {
    PlanSession session = new PlanSession();
    session.markStart(0, 64, 0);
    session.markEnd(40, 66, 0);
    for (int press = 0; press < 3 * DeckPlanner.MAX_DEPTH_HALF_BLOCKS; press++) {
      session.adjustDepth(1);
      session.moveBottom(press % 7 == 0 ? -3 : 1);
      DeckPlan plan = session.plan();
      assertEquals(
          0.0,
          DeckPlanner.straightLength(40, 2, plan.shape(), BridgeType.HANGING, true),
          1e-6,
          plan.toString());
    }
  }

  private static int deepestLevelDeck(boolean stairs) {
    PlanSession session = new PlanSession();
    session.setMaterial(stairs ? "minecraft:oak_slab" : "minecraft:smooth_stone_slab", stairs);
    session.markStart(0, 64, 0);
    session.markEnd(48, 64, 0);
    session.moveBottom(24 - session.plan().shape().bottomColumn());
    for (int click = 0; click < DeckPlanner.MAX_DEPTH_HALF_BLOCKS; click++) {
      session.adjustDepth(1);
      assertEquals(0, session.plan().jumpCount(), session.plan().toString());
    }
    return session.plan().shape().depthHalfBlocks();
  }

  @Test
  void movingTheBottomStopsBeforeTheDeckNeedsAJump() {
    PlanSession session = new PlanSession();
    session.markStart(0, 64, 0);
    session.markEnd(24, 64, 0);
    DeckShape initial = session.plan().shape();
    session.moveBottom(-1000);
    assertEquals(initial, session.plan().shape(), "the bottom at the first column needs a jump");
    for (int click = 0; click < initial.bottomColumn(); click++) {
      session.moveBottom(-1);
      assertEquals(0, session.plan().jumpCount(), session.plan().toString());
    }
    assertTrue(session.plan().shape().bottomColumn() > 1, session.plan().toString());
  }

  @Test
  void endTooSteepToWalkIsNotTaken() {
    PlanSession session = new PlanSession();
    session.markStart(0, 64, 0);
    assertEquals(EndsCheck.TOO_STEEP, session.markEnd(10, 70, 0));
    assertNull(session.plan());
    session.markEnd(30, 70, 0);
    assertEquals(EndsCheck.TOO_STEEP, session.markStart(20, 64, 0));
    assertNull(session.plan());
    assertEquals(EndsCheck.VALID, session.markStart(0, 64, 0), "the steep end was dropped");
    assertNull(session.plan());
  }

  @Test
  void widthAndMaterialAreChoicesThatOutliveThePlan() {
    PlanSession session = new PlanSession();
    assertEquals(DeckWidth.SINGLE, session.width());
    assertEquals(PlanSession.DEFAULT_MATERIAL_SLAB_ID, session.materialSlabId());
    session.widenLeft(2);
    session.widenRight(1);
    session.widenLeft(-1);
    session.setMaterial("minecraft:spruce_slab", true);
    session.markStart(0, 64, 0);
    session.markEnd(6, 64, 0);
    session.clear();
    assertEquals(new DeckWidth(1, 1), session.width());
    assertEquals("minecraft:spruce_slab", session.materialSlabId());
  }

  @Test
  void clearForgetsEverything() {
    PlanSession session = new PlanSession();
    session.markStart(0, 64, 0);
    session.markEnd(6, 64, 0);
    session.clear();
    assertFalse(session.hasStart());
    assertNull(session.plan());
    assertEquals(EndsCheck.NO_START, session.markEnd(6, 64, 0));
  }

  @Test
  void diagonalDeckStepsAlongTheLongerAxisAndDriftsSideways() {
    PlanSession session = new PlanSession();
    session.markStart(0, 64, 0);
    assertEquals(EndsCheck.VALID, session.markEnd(3, 64, -12));
    assertEquals(12, session.plan().span());
    assertEquals(0, session.stepX());
    assertEquals(-1, session.stepZ());
    // Heading north, the right-hand side is east: the end is 3 rows to the right.
    assertEquals(3, session.sideShift(12));
  }

  @Test
  void diagonalDeckIsJoinedBySidesFromEndToEndAtAnyAngle() {
    int[][] ends = {{12, 0}, {12, 5}, {9, 9}, {-9, 9}, {4, -17}, {-30, -11}, {2, 2}, {-1, 6}};
    for (int[] end : ends) {
      PlanSession session = new PlanSession();
      session.markStart(0, 64, 0);
      assertEquals(EndsCheck.VALID, session.markEnd(end[0], 64, end[1]));
      DeckPlan plan = session.plan();
      assertEquals(Math.max(Math.abs(end[0]), Math.abs(end[1])), plan.span());
      String label = end[0] + "," + end[1];
      // Walk the deck as a player would: start block, every column, end block. Each column is a
      // straight run of cells across; the next one must share a row with it, one block ahead.
      int previousFirst = 0;
      int previousLast = 0;
      for (int distance = 1; distance <= plan.span(); distance++) {
        int from = session.sideShift(distance - 1);
        int to = session.sideShift(distance);
        int first = distance == plan.span() ? to : Math.min(from, to);
        int last = distance == plan.span() ? to : Math.max(from, to);
        assertTrue(first <= previousLast && last >= previousFirst, label + " @" + distance);
        previousFirst = first;
        previousLast = last;
      }
      int endX = session.stepX() * plan.span() - session.stepZ() * session.sideShift(plan.span());
      int endZ = session.stepZ() * plan.span() + session.stepX() * session.sideShift(plan.span());
      assertEquals(end[0], endX, label);
      assertEquals(end[1], endZ, label);
    }
  }
}
