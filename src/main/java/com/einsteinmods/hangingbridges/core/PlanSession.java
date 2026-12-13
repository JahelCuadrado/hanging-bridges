package com.einsteinmods.hangingbridges.core;

import org.jspecify.annotations.Nullable;

/**
 * The bridge being planned: its start and end blocks, the shape of its deck and the plan, which is
 * recomputed only when one of them changes. Single-threaded (the client thread owns it).
 */
public final class PlanSession {
  /** The slab a new session builds with: oak, the first wood. */
  public static final String DEFAULT_MATERIAL_SLAB_ID = "minecraft:oak_slab";

  private boolean hasStart;
  private int startX;
  private int startY;
  private int startZ;
  private boolean hasEnd;
  private int endX;
  private int endY;
  private int endZ;
  private int stepX;
  private int stepZ;
  private @Nullable DeckPlan plan;
  private DeckWidth width = DeckWidth.SINGLE;
  private String materialSlabId = DEFAULT_MATERIAL_SLAB_ID;

  /**
   * Marks the start of the bridge. With an end already marked the deck is planned again from the
   * walkable default shape; if the two no longer fit together the end is dropped.
   *
   * @return {@link EndsCheck#VALID}, or why the marked end no longer fits (and was dropped)
   */
  public EndsCheck markStart(int x, int y, int z) {
    hasStart = true;
    startX = x;
    startY = y;
    startZ = z;
    plan = null;
    if (!hasEnd) {
      return EndsCheck.VALID;
    }
    EndsCheck check = planBetweenEnds(endX, endY, endZ);
    if (check != EndsCheck.VALID) {
      hasEnd = false;
    }
    return check;
  }

  /**
   * Marks the end of the bridge and plans the deck from the walkable default shape. A block that
   * does not fit with the start, or is too steep to walk to from it, is not taken.
   *
   * @return {@link EndsCheck#VALID} when planned, otherwise why the block cannot be the end
   */
  public EndsCheck markEnd(int x, int y, int z) {
    if (!hasStart) {
      return EndsCheck.NO_START;
    }
    return planBetweenEnds(x, y, z);
  }

  /**
   * Lowers (positive) or raises (negative) the bottom of the deck, within 0 and {@link
   * DeckPlanner#MAX_DEPTH_HALF_BLOCKS} below the lower end. A change that would make the deck need
   * a jump is not taken.
   *
   * @return false when there is no plan to change
   */
  public boolean adjustDepth(int halfBlocks) {
    DeckPlan current = plan;
    if (current == null) {
      return false;
    }
    DeckShape shape = current.shape();
    int depth =
        Math.clamp(
            (long) shape.depthHalfBlocks() + halfBlocks, 0, DeckPlanner.MAX_DEPTH_HALF_BLOCKS);
    replan(current, new DeckShape(depth, shape.bottomColumn()));
    return true;
  }

  /**
   * Moves the bottom of the deck toward the end (positive) or the start (negative), staying at
   * least one block from each. A move that would make the deck need a jump is not taken.
   *
   * @return false when there is no plan to change
   */
  public boolean moveBottom(int blocks) {
    DeckPlan current = plan;
    if (current == null) {
      return false;
    }
    DeckShape shape = current.shape();
    int column = Math.clamp((long) shape.bottomColumn() + blocks, 1, current.span() - 1);
    replan(current, new DeckShape(shape.depthHalfBlocks(), column));
    return true;
  }

  /** How wide the deck is; kept when the ends change, like the material. */
  public DeckWidth width() {
    return width;
  }

  /** Adds (positive) or removes (negative) rows on the left of the marked line. */
  public void widenLeft(int rows) {
    width = width.widenedLeft(rows);
  }

  /** Adds (positive) or removes (negative) rows on the right of the marked line. */
  public void widenRight(int rows) {
    width = width.widenedRight(rows);
  }

  /** Id of the slab the deck is built from, such as {@code minecraft:oak_slab}. */
  public String materialSlabId() {
    return materialSlabId;
  }

  public void setMaterialSlabId(String slabId) {
    materialSlabId = slabId;
  }

  /** Forgets both ends and the plan (width and material stay, as the player's choices). */
  public void clear() {
    hasStart = false;
    hasEnd = false;
    plan = null;
  }

  public boolean hasStart() {
    return hasStart;
  }

  public int startX() {
    return startX;
  }

  public int startY() {
    return startY;
  }

  public int startZ() {
    return startZ;
  }

  /** X direction from the start to the end (-1, 0 or 1); meaningful only with a plan. */
  public int stepX() {
    return stepX;
  }

  /** Z direction from the start to the end (-1, 0 or 1); meaningful only with a plan. */
  public int stepZ() {
    return stepZ;
  }

  /** The deck between both ends, or null until both are marked. */
  public @Nullable DeckPlan plan() {
    return plan;
  }

  /**
   * Plans the deck from the start to the given end and takes that end; an end that does not fit (or
   * leaves no walkable deck) changes nothing.
   */
  private EndsCheck planBetweenEnds(int x, int y, int z) {
    int deltaX = x - startX;
    int deltaY = y - startY;
    int deltaZ = z - startZ;
    EndsCheck check = EndsCheck.of(deltaX, deltaY, deltaZ);
    if (check != EndsCheck.VALID) {
      return check;
    }
    int span = Math.abs(deltaX) + Math.abs(deltaZ);
    DeckShape shape = DeckPlanner.walkableShape(span, deltaY);
    if (shape == null) {
      return EndsCheck.TOO_STEEP;
    }
    hasEnd = true;
    endX = x;
    endY = y;
    endZ = z;
    stepX = Integer.signum(deltaX);
    stepZ = Integer.signum(deltaZ);
    plan = DeckPlanner.plan(span, deltaY, shape);
    return check;
  }

  /** Takes the new shape unless its deck would need a jump. */
  private void replan(DeckPlan current, DeckShape shape) {
    if (shape.equals(current.shape())) {
      return;
    }
    DeckPlan candidate = DeckPlanner.plan(current.span(), current.heightDifference(), shape);
    if (candidate.jumpCount() == 0) {
      plan = candidate;
    }
  }
}
