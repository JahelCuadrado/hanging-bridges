package com.einsteinmods.hangingbridges.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StairsTest {
  /** Span and height difference of the bridges measured on 2026-12-18, before stairs. */
  private static final int[][] MEASURED = {{12, 4}, {20, 4}, {40, 10}};

  @Test
  void stairsLetTheBottomMoveFurther() {
    for (BridgeType type : new BridgeType[] {BridgeType.HANGING, BridgeType.HUMPBACK}) {
      for (int[] bridge : MEASURED) {
        int span = bridge[0];
        int heightDifference = bridge[1];
        DeckShape start = DeckPlanner.walkableShape(span, heightDifference, type);
        assertNotNull(start);
        int[] slabsOnly = reach(span, heightDifference, start, type, false);
        int[] withStairs = reach(span, heightDifference, start, type, true);
        String where = type + " span " + span + " height " + heightDifference;
        assertTrue(withStairs[0] <= slabsOnly[0] && withStairs[1] >= slabsOnly[1], where);
        assertTrue(
            withStairs[1] - withStairs[0] > slabsOnly[1] - slabsOnly[0],
            where
                + ": slabs "
                + slabsOnly[0]
                + ".."
                + slabsOnly[1]
                + ", stairs "
                + withStairs[0]
                + ".."
                + withStairs[1]);
      }
    }
  }

  @Test
  void everyDeckWithStairsWalksAndItsStairsClimbTheRightWay() {
    int stairDecks = 0;
    for (BridgeType type : new BridgeType[] {BridgeType.HANGING, BridgeType.HUMPBACK}) {
      for (int span = EndsCheck.MIN_SPAN; span <= 40; span++) {
        for (int height = -span / 2; height <= span / 2; height++) {
          for (int depth = 0; depth <= 24; depth += 3) {
            for (int column = 1; column < span; column++) {
              DeckPlan plan =
                  DeckPlanner.plan(span, height, new DeckShape(depth, column), type, true);
              if (plan.jumpCount() == 0) {
                assertWalkable(plan);
                if (plan.hasStairs()) {
                  stairDecks++;
                }
              }
            }
          }
        }
      }
    }
    assertTrue(stairDecks > 0, "some deck needs stairs");
  }

  @Test
  void decksThatCurveAndWalkOnSlabsStayTheSame() {
    for (int column = 1; column < 24; column++) {
      DeckShape shape = new DeckShape(4, column);
      DeckPlan slabs = DeckPlanner.plan(24, 2, shape);
      // Past a fully curved deck, stairs keep curving where slabs climb straight: they differ.
      if (slabs.jumpCount() == 0
          && DeckPlanner.straightLength(24, 2, shape, BridgeType.HANGING, false) == 0.0) {
        DeckPlan stairs =
            DeckPlanner.plan(24, 2, new DeckShape(4, column), BridgeType.HANGING, true);
        assertFalse(stairs.hasStairs(), stairs.toString());
        assertEquals(slabs.toString(), stairs.toString());
      }
    }
  }

  @Test
  void stairsLetAnArchDeckCurveAboutTwiceAsHigh() {
    // The test world's gorge: 24 blocks long, the far bank 3 higher.
    int slabs = highestArchCurve(false);
    int stairs = highestArchCurve(true);
    assertTrue(stairs >= 2 * slabs, "slabs " + slabs + ", stairs " + stairs);
  }

  @Test
  void everyArchDeckWithStairsWalks() {
    int stairDecks = 0;
    for (int span = EndsCheck.MIN_SPAN; span <= 32; span++) {
      for (int height = -span / 2; height <= span / 2; height++) {
        for (int rise = 0; rise <= 40; rise += 4) {
          for (int crown = 1; crown < span; crown += 3) {
            DeckPlan plan =
                DeckPlanner.plan(
                    span, height, new DeckShape(8, crown, rise), BridgeType.ARCH, true);
            if (plan.jumpCount() == 0) {
              assertWalkable(plan);
              for (int column = 0; column < plan.columnCount(); column++) {
                assertTrue(
                    plan.archBottomHalfHeight(column) < plan.surfaceHalfHeight(column),
                    "the arch stays under its deck: " + plan);
              }
              if (plan.hasStairs()) {
                stairDecks++;
              }
            }
          }
        }
      }
    }
    assertTrue(stairDecks > 0, "some arch deck needs stairs");
  }

  @Test
  void aMaterialWithoutStairsKeepsTheBottomAndSaysWhy() {
    PlanSession session = new PlanSession();
    session.setMaterial("minecraft:smooth_stone_slab", false);
    session.markStart(0, 64, 0);
    session.markEnd(12, 68, 0);
    DeckShape before = session.plan().shape();
    Reshape last = Reshape.TAKEN;
    for (int click = 0; click < 12 && last == Reshape.TAKEN; click++) {
      last = session.moveBottom(1);
    }
    assertEquals(Reshape.NEEDS_STAIRS, last);
    assertFalse(session.plan().hasStairs());
    assertTrue(session.plan().shape().bottomColumn() >= before.bottomColumn());

    session.setMaterial(PlanSession.DEFAULT_MATERIAL_SLAB_ID, true);
    assertEquals(Reshape.TAKEN, session.moveBottom(1));
    assertTrue(session.plan().hasStairs(), session.plan().toString());
  }

  private static int highestArchCurve(boolean stairs) {
    PlanSession session = new PlanSession();
    session.setMaterial(
        stairs ? "minecraft:stone_brick_slab" : "minecraft:smooth_stone_slab", stairs);
    session.setType(BridgeType.ARCH);
    session.markStart(0, 64, 0);
    session.markEnd(24, 67, 0);
    for (int click = 0; click < DeckPlanner.MAX_DEPTH_HALF_BLOCKS; click++) {
      session.adjustDeckRise(1);
      assertEquals(0, session.plan().jumpCount(), session.plan().toString());
    }
    return session.plan().shape().deckRiseHalfBlocks();
  }

  /** Lowest and highest bottom column the arrows reach from {@code start}, one block a press. */
  private static int[] reach(
      int span, int heightDifference, DeckShape start, BridgeType type, boolean stairs) {
    int[] ends = new int[2];
    for (int side = 0; side < 2; side++) {
      int direction = side == 0 ? -1 : 1;
      int column = start.bottomColumn();
      while (column + direction >= 1
          && column + direction <= span - 1
          && DeckPlanner.plan(
                      span,
                      heightDifference,
                      new DeckShape(start.depthHalfBlocks(), column + direction),
                      type,
                      stairs)
                  .jumpCount()
              == 0) {
        column += direction;
      }
      ends[side] = column;
    }
    return ends;
  }

  /**
   * Walks the deck from end to end with the real block shapes: every step is at most half a block,
   * a stair's lower step counting as a surface half a block under its top on the side away from its
   * back.
   */
  private static void assertWalkable(DeckPlan plan) {
    int columns = plan.columnCount();
    int[] surfaces = new int[columns + 2];
    surfaces[columns + 1] = 2 * plan.heightDifference();
    for (int column = 0; column < columns; column++) {
      surfaces[column + 1] = plan.surfaceHalfHeight(column);
    }
    for (int step = 0; step <= columns; step++) {
      int from = surfaces[step];
      int to = surfaces[step + 1];
      // Entering column step+1 from the start's side, or column step from the end's side.
      PieceKind entered = step < columns ? plan.piece(step) : null;
      PieceKind left = step > 0 ? plan.piece(step - 1) : null;
      int fromSide = left == PieceKind.STAIRS_RISING_TO_START ? from - 1 : from;
      int toSide = entered == PieceKind.STAIRS_RISING_TO_END ? to - 1 : to;
      assertTrue(Math.abs(toSide - fromSide) <= 1, "step " + step + " in " + plan);
    }
    for (int column = 0; column < columns; column++) {
      PieceKind piece = plan.piece(column);
      int surface = surfaces[column + 1];
      if (piece == PieceKind.STAIRS_RISING_TO_END) {
        assertEquals(surface - 2, surfaces[column], "stair back faces the end: " + plan);
      } else if (piece == PieceKind.STAIRS_RISING_TO_START) {
        assertEquals(surface - 2, surfaces[column + 2], "stair back faces the start: " + plan);
      }
      if (piece == PieceKind.STAIRS_RISING_TO_END || piece == PieceKind.STAIRS_RISING_TO_START) {
        assertEquals(0, Math.floorMod(surface, 2), "a stair's top is a whole block: " + plan);
      }
    }
  }
}
