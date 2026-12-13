package com.einsteinmods.hangingbridges.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DeckPlannerTest {
  @Test
  void centredBottomOnLevelEndsIsSymmetricAndReachesItsDepth() {
    DeckPlan plan = DeckPlanner.plan(20, 0, new DeckShape(6, 10));
    assertEquals(19, plan.columnCount());
    for (int column = 0; column < plan.columnCount(); column++) {
      assertEquals(
          plan.surfaceHalfHeight(column),
          plan.surfaceHalfHeight(plan.columnCount() - 1 - column),
          plan.toString());
    }
    assertEquals(-6, plan.lowestHalfHeight());
    assertEquals(-6, plan.surfaceHalfHeight(9));
  }

  @Test
  void pieceBlockSitsRightUnderTheSurface() {
    // Depth 3 half blocks: surfaces 0 (top slab in block 0), -1 (bottom slab in block 0),
    // -2 (top slab in block -1), -3 (bottom slab in block -1).
    DeckPlan plan = DeckPlanner.plan(8, 0, new DeckShape(3, 4));
    for (int column = 0; column < plan.columnCount(); column++) {
      int surface = plan.surfaceHalfHeight(column);
      int expected = plan.piece(column) == PieceKind.BOTTOM_SLAB ? (surface + 1) / 2 : surface / 2;
      assertEquals(expected, plan.pieceBlockY(column), plan.toString());
    }
    assertEquals(-1, plan.pieceBlockY(3), plan.toString());
  }

  @Test
  void bottomSitsWhereThePlayerPutsIt() {
    DeckPlan plan = DeckPlanner.plan(20, 0, new DeckShape(6, 5));
    assertEquals(-6, plan.surfaceHalfHeight(4), plan.toString());
    assertEquals(-6, plan.lowestHalfHeight());
  }

  @Test
  void zeroDepthOnLevelEndsIsAFlatDeckOfTopSlabs() {
    DeckPlan plan = DeckPlanner.plan(8, 0, new DeckShape(0, 4));
    for (int column = 0; column < plan.columnCount(); column++) {
      assertEquals(0, plan.surfaceHalfHeight(column));
      assertEquals(PieceKind.TOP_SLAB, plan.piece(column));
    }
    assertEquals(0, plan.jumpCount());
  }

  @Test
  void defaultShapeHangsLikeARopeWithItsBottomTowardTheLowerEnd() {
    assertEquals(new DeckShape(4, 12), DeckPlanner.defaultShape(24, 0));
    assertTrue(DeckPlanner.defaultShape(30, -4).bottomColumn() > 15);
    assertTrue(DeckPlanner.defaultShape(30, 4).bottomColumn() < 15);
    DeckShape tiny = DeckPlanner.defaultShape(2, 0);
    assertEquals(1, tiny.bottomColumn());
  }

  @Test
  void defaultBridgeNeedsNoJumps() {
    for (int span = 6; span <= EndsCheck.MAX_SPAN; span += 11) {
      DeckPlan plan = DeckPlanner.plan(span, 0, DeckPlanner.defaultShape(span, 0));
      assertEquals(0, plan.jumpCount(), plan.toString());
    }
  }

  @Test
  void walkableShapeIsTheRopeWhenTheRopeWalks() {
    assertEquals(DeckPlanner.defaultShape(24, 0), DeckPlanner.walkableShape(24, 0));
  }

  @Test
  void walkableShapeNeverNeedsAJump() {
    for (int span = EndsCheck.MIN_SPAN; span <= EndsCheck.MAX_SPAN; span += 3) {
      for (int heightDifference = -span / 2; heightDifference <= span / 2; heightDifference += 2) {
        DeckShape shape = DeckPlanner.walkableShape(span, heightDifference);
        if (shape != null) {
          DeckPlan plan = DeckPlanner.plan(span, heightDifference, shape);
          assertEquals(0, plan.jumpCount(), plan.toString());
        }
      }
    }
    // Steep but long enough: 12 half-block steps up across 30 blocks.
    assertNotNull(DeckPlanner.walkableShape(30, 6));
  }

  @Test
  void noWalkableShapeBetweenEndsTooSteepToWalk() {
    // Each step climbs at most half a block: 10 steps cannot climb 6 blocks.
    assertNull(DeckPlanner.walkableShape(10, 6));
    assertNull(DeckPlanner.walkableShape(10, -6));
  }

  @Test
  void fullBlockOnlyWhereANeighbourIsABlockOrMoreBelow() {
    for (int span = EndsCheck.MIN_SPAN; span <= EndsCheck.MAX_SPAN; span += 5) {
      for (int depth = 0; depth <= DeckPlanner.MAX_DEPTH_HALF_BLOCKS; depth += 9) {
        DeckPlan plan = DeckPlanner.plan(span, span % 7 - 3, new DeckShape(depth, 1 + span / 3));
        int[] walk = walk(plan);
        for (int column = 0; column < plan.columnCount(); column++) {
          int surface = walk[column + 1];
          boolean neighbourBelow = walk[column] <= surface - 2 || walk[column + 2] <= surface - 2;
          PieceKind expected =
              Math.floorMod(surface, 2) != 0
                  ? PieceKind.BOTTOM_SLAB
                  : neighbourBelow ? PieceKind.FULL_BLOCK : PieceKind.TOP_SLAB;
          assertEquals(expected, plan.piece(column), plan.toString());
        }
      }
    }
  }

  @Test
  void jumpCountMatchesTheSteepSteps() {
    DeckPlan plan = DeckPlanner.plan(6, 5, new DeckShape(3, 2));
    int[] walk = walk(plan);
    int steep = 0;
    for (int step = 0; step + 1 < walk.length; step++) {
      if (Math.abs(walk[step + 1] - walk[step]) >= 2) {
        steep++;
      }
    }
    assertEquals(steep, plan.jumpCount());
  }

  @Test
  void rejectsOutOfRangeInput() {
    DeckShape shape = new DeckShape(2, 1);
    assertThrows(IllegalArgumentException.class, () -> DeckPlanner.plan(1, 0, shape));
    assertThrows(
        IllegalArgumentException.class, () -> DeckPlanner.plan(EndsCheck.MAX_SPAN + 1, 0, shape));
    assertThrows(IllegalArgumentException.class, () -> DeckPlanner.plan(10, 65, shape));
    assertThrows(
        IllegalArgumentException.class,
        () -> DeckPlanner.plan(10, 0, new DeckShape(DeckPlanner.MAX_DEPTH_HALF_BLOCKS + 1, 5)));
    assertThrows(
        IllegalArgumentException.class, () -> DeckPlanner.plan(10, 0, new DeckShape(2, 0)));
    assertThrows(
        IllegalArgumentException.class, () -> DeckPlanner.plan(10, 0, new DeckShape(2, 10)));
  }

  private static int[] walk(DeckPlan plan) {
    int[] walk = new int[plan.span() + 1];
    walk[plan.span()] = plan.heightDifference() * 2;
    for (int column = 0; column < plan.columnCount(); column++) {
      walk[column + 1] = plan.surfaceHalfHeight(column);
    }
    return walk;
  }
}
