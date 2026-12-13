package com.einsteinmods.hangingbridges.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
    assertEquals(EndsCheck.NOT_ALIGNED, session.markEnd(5, 64, 5));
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

    assertEquals(EndsCheck.NOT_ALIGNED, session.markStart(0, 64, 3));
    assertNull(session.plan());
    assertEquals(EndsCheck.VALID, session.markStart(0, 64, 0));
    assertNull(session.plan(), "the dropped end stays dropped");
  }

  @Test
  void depthAndBottomChangeWithinTheirLimitsAndOnlyWithAPlan() {
    PlanSession session = new PlanSession();
    assertFalse(session.adjustDepth(1));
    assertFalse(session.moveBottom(1));
    session.markStart(0, 64, 0);
    session.markEnd(0, 64, 24);
    DeckShape initial = session.plan().shape();

    assertTrue(session.adjustDepth(-1));
    assertEquals(initial.depthHalfBlocks() - 1, session.plan().shape().depthHalfBlocks());
    assertEquals(initial.bottomColumn(), session.plan().shape().bottomColumn());
    session.adjustDepth(-1000);
    assertEquals(0, session.plan().shape().depthHalfBlocks());

    assertTrue(session.moveBottom(3));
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
      assertTrue(session.adjustDepth(1));
      assertEquals(0, session.plan().jumpCount(), session.plan().toString());
    }
    int deepest = session.plan().shape().depthHalfBlocks();
    assertTrue(deepest >= initial.depthHalfBlocks(), session.plan().toString());
    assertTrue(deepest < DeckPlanner.MAX_DEPTH_HALF_BLOCKS, session.plan().toString());

    session.adjustDepth(1000);
    assertEquals(deepest, session.plan().shape().depthHalfBlocks(), "a jump is never taken");
  }

  @Test
  void levelDeckSinksToAlmostAQuarterOfItsSpan() {
    PlanSession session = new PlanSession();
    session.markStart(0, 64, 0);
    session.markEnd(48, 64, 0);
    session.moveBottom(24 - session.plan().shape().bottomColumn());
    for (int click = 0; click < DeckPlanner.MAX_DEPTH_HALF_BLOCKS; click++) {
      session.adjustDepth(1);
      assertEquals(0, session.plan().jumpCount(), session.plan().toString());
    }
    // Half parabolas alone stopped at 7 blocks; straight walkable sides around a curved bottom
    // reach 10.5 (a sharp V would reach 12).
    assertEquals(21, session.plan().shape().depthHalfBlocks(), session.plan().toString());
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
    session.setMaterialSlabId("minecraft:spruce_slab");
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
}
