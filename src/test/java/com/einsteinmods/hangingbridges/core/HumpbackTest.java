package com.einsteinmods.hangingbridges.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HumpbackTest {
  @Test
  void humpbackIsTheHangingDeckUpsideDown() {
    DeckShape shape = new DeckShape(6, 10);
    DeckPlan hanging = DeckPlanner.plan(20, 0, shape, BridgeType.HANGING);
    DeckPlan humpback = DeckPlanner.plan(20, 0, shape, BridgeType.HUMPBACK);
    assertEquals(BridgeType.HUMPBACK, humpback.type());
    for (int column = 0; column < humpback.columnCount(); column++) {
      assertEquals(
          -hanging.surfaceHalfHeight(column),
          humpback.surfaceHalfHeight(column),
          humpback.toString());
    }
    assertEquals(6, humpback.surfaceHalfHeight(9));
    assertEquals(0, humpback.lowestHalfHeight());
  }

  @Test
  void humpbackPeakRisesAboveTheHigherEnd() {
    DeckPlan plan = DeckPlanner.plan(24, 3, new DeckShape(4, 14), BridgeType.HUMPBACK);
    int highest = Integer.MIN_VALUE;
    for (int column = 0; column < plan.columnCount(); column++) {
      highest = Math.max(highest, plan.surfaceHalfHeight(column));
    }
    assertEquals(3 * 2 + 4, highest, plan.toString());
  }

  @Test
  void humpbackPiecesFollowTheirSurfaces() {
    DeckPlan plan = DeckPlanner.plan(16, 0, new DeckShape(5, 8), BridgeType.HUMPBACK);
    for (int column = 0; column < plan.columnCount(); column++) {
      boolean halfBlock = Math.floorMod(plan.surfaceHalfHeight(column), 2) != 0;
      assertEquals(halfBlock, plan.piece(column) == PieceKind.BOTTOM_SLAB, plan.toString());
    }
  }

  @Test
  void walkableHumpbackNeverNeedsAJump() {
    for (int span = EndsCheck.MIN_SPAN; span <= 48; span++) {
      for (int heightDifference = -span / 2; heightDifference <= span / 2; heightDifference++) {
        DeckShape shape = DeckPlanner.walkableShape(span, heightDifference, BridgeType.HUMPBACK);
        assertEquals(
            DeckPlanner.walkableShape(span, -heightDifference, BridgeType.HANGING),
            shape,
            span + " / " + heightDifference);
        if (shape == null) {
          continue;
        }
        DeckPlan plan = DeckPlanner.plan(span, heightDifference, shape, BridgeType.HUMPBACK);
        assertEquals(0, plan.jumpCount(), plan.toString());
      }
    }
    assertNull(DeckPlanner.walkableShape(10, 6, BridgeType.HUMPBACK));
  }

  @Test
  void sessionSwitchesTypeAndReplansWalkable() {
    PlanSession session = new PlanSession();
    assertEquals(BridgeType.HANGING, session.type());
    session.markStart(0, 64, 0);
    session.markEnd(24, 64, 0);
    DeckPlan hanging = session.plan();
    assertNotNull(hanging);
    assertTrue(hanging.lowestHalfHeight() < 0);

    session.setType(BridgeType.HUMPBACK);
    DeckPlan humpback = session.plan();
    assertNotNull(humpback);
    assertEquals(BridgeType.HUMPBACK, humpback.type());
    assertEquals(DeckPlanner.walkableShape(24, 0, BridgeType.HUMPBACK), humpback.shape());
    assertEquals(0, humpback.lowestHalfHeight());

    int peak = humpback.surfaceHalfHeight(humpback.shape().bottomColumn() - 1);
    session.adjustDepth(1);
    DeckPlan higher = session.plan();
    assertNotNull(higher);
    assertNotEquals(humpback.shape(), higher.shape());
    assertTrue(higher.surfaceHalfHeight(higher.shape().bottomColumn() - 1) > peak);
  }

  @Test
  void typeIsKeptWhenTheEndsChange() {
    PlanSession session = new PlanSession();
    session.setType(BridgeType.HUMPBACK);
    session.clear();
    session.markStart(0, 64, 0);
    session.markEnd(0, 64, 20);
    DeckPlan plan = session.plan();
    assertNotNull(plan);
    assertEquals(BridgeType.HUMPBACK, plan.type());
  }

  @Test
  void typesCycleInOrder() {
    assertEquals(BridgeType.HUMPBACK, BridgeType.HANGING.next());
    assertEquals(BridgeType.ARCH, BridgeType.HUMPBACK.next());
    assertEquals(BridgeType.HANGING, BridgeType.ARCH.next());
  }
}
