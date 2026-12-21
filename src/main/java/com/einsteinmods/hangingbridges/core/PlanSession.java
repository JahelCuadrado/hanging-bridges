package com.einsteinmods.hangingbridges.core;

import org.jspecify.annotations.Nullable;

/**
 * The bridge being planned: its start and end blocks, the shape of its deck and the plan, which is
 * recomputed only when one of them changes. Single-threaded (the client thread owns it).
 */
public final class PlanSession {
  /** The slab a new session builds with: oak, the first wood. */
  public static final String DEFAULT_MATERIAL_SLAB_ID = "minecraft:oak_slab";

  /** Blocks of straight ramp below which two decks count as equally curved. */
  private static final double STRAIGHT_TOLERANCE = 1e-6;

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
  private int lateral;
  private @Nullable DeckPlan plan;
  private BridgeType type = BridgeType.HANGING;
  private DeckWidth width = DeckWidth.SINGLE;
  private String materialSlabId = DEFAULT_MATERIAL_SLAB_ID;
  private boolean materialHasStairs = true;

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
   * Moves the middle of the deck away from (positive) or toward (negative) the ends: lower for a
   * hanging deck, higher for a humpback. Within 0 and {@link DeckPlanner#MAX_DEPTH_HALF_BLOCKS}
   * past the nearer end. For an arch, its feet below the ends, whatever the deck's curve ({@link
   * #adjustDeckRise}). A change that would make the deck need a jump is not taken; stairs are used
   * where slabs alone would, if the material has them.
   */
  public Reshape adjustDepth(int halfBlocks) {
    DeckPlan current = plan;
    if (current == null) {
      return Reshape.NO_PLAN;
    }
    DeckShape shape = current.shape();
    int depth =
        Math.clamp(
            (long) shape.depthHalfBlocks() + halfBlocks, 0, DeckPlanner.MAX_DEPTH_HALF_BLOCKS);
    return replan(current, new DeckShape(depth, shape.bottomColumn(), shape.deckRiseHalfBlocks()));
  }

  /**
   * Curves an arch's deck up (positive) or back toward the straight ramp (negative), within 0 and
   * {@link DeckPlanner#MAX_DEPTH_HALF_BLOCKS} at the crown; the arch's feet stay put. A change that
   * would make the deck need a jump is not taken; stairs are used where slabs alone would, if the
   * material has them.
   *
   * @return {@link Reshape#NO_PLAN} when there is no arch plan to change
   */
  public Reshape adjustDeckRise(int halfBlocks) {
    DeckPlan current = plan;
    if (current == null || current.type() != BridgeType.ARCH) {
      return Reshape.NO_PLAN;
    }
    DeckShape shape = current.shape();
    int rise =
        Math.clamp(
            (long) shape.deckRiseHalfBlocks() + halfBlocks, 0, DeckPlanner.MAX_DEPTH_HALF_BLOCKS);
    return replan(current, new DeckShape(shape.depthHalfBlocks(), shape.bottomColumn(), rise));
  }

  /**
   * Moves the bottom of the deck toward the end (positive) or the start (negative), staying at
   * least one block from each. A move that would make the deck need a jump is not taken; stairs are
   * used where slabs alone would, if the material has them.
   */
  public Reshape moveBottom(int blocks) {
    DeckPlan current = plan;
    if (current == null) {
      return Reshape.NO_PLAN;
    }
    DeckShape shape = current.shape();
    int column = Math.clamp((long) shape.bottomColumn() + blocks, 1, current.span() - 1);
    return replan(
        current, new DeckShape(shape.depthHalfBlocks(), column, shape.deckRiseHalfBlocks()));
  }

  /** The kind of bridge; kept when the ends change, like the material. */
  public BridgeType type() {
    return type;
  }

  /**
   * Switches the kind of bridge; a planned deck starts again from the new type's walkable default
   * shape (the same ends always walk as either type).
   */
  public void setType(BridgeType newType) {
    if (newType == type) {
      return;
    }
    type = newType;
    DeckPlan current = plan;
    if (current == null) {
      return;
    }
    DeckShape shape = DeckPlanner.walkableShape(current.span(), current.heightDifference(), type);
    if (shape != null) {
      plan = DeckPlanner.plan(current.span(), current.heightDifference(), shape, type);
    }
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

  /**
   * Builds the deck from another slab. A material without stairs is only offered while the deck has
   * none, so the plan stays as it is.
   *
   * @param hasStairs whether stairs of the same material exist, letting later reshapes use them
   */
  public void setMaterial(String slabId, boolean hasStairs) {
    materialSlabId = slabId;
    materialHasStairs = hasStairs;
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

  /**
   * X step of one column along the bridge's longer axis, toward the end (-1, 0 or 1; exactly one of
   * this and {@link #stepZ} is not 0); meaningful only with a plan. The right-hand side, where rows
   * and the diagonal drift go, is {@code (-stepZ, stepX)}.
   */
  public int stepX() {
    return stepX;
  }

  /** Z step of one column along the bridge's longer axis, toward the end; see {@link #stepX}. */
  public int stepZ() {
    return stepZ;
  }

  /**
   * Rows the deck's centre line has drifted to the right at a distance from the start (0 to the
   * span), for a diagonal bridge; always 0 for a straight one. Column {@code d} (1-based distance)
   * covers the rows between {@code sideShift(d - 1)} and {@code sideShift(d)}, widened by {@link
   * #width}. Meaningful only with a plan.
   */
  public int sideShift(int distance) {
    DeckPlan current = plan;
    return current == null ? 0 : DeckSkew.shift(lateral, current.span(), distance);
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
    int span = EndsCheck.span(deltaX, deltaZ);
    DeckShape shape = DeckPlanner.walkableShape(span, deltaY, type);
    if (shape == null) {
      return EndsCheck.TOO_STEEP;
    }
    hasEnd = true;
    endX = x;
    endY = y;
    endZ = z;
    // Columns step along the longer axis (X on a tie); the rest is sideways drift.
    boolean alongX = Math.abs(deltaX) >= Math.abs(deltaZ);
    stepX = alongX ? Integer.signum(deltaX) : 0;
    stepZ = alongX ? 0 : Integer.signum(deltaZ);
    lateral = -deltaX * stepZ + deltaZ * stepX;
    plan = DeckPlanner.plan(span, deltaY, shape, type);
    return check;
  }

  /**
   * Whether {@code shape} would turn more of the deck into straight ramps than the current plan: a
   * deck pushed past what its curve can walk loses its hanging look (two ramps into a flat bottom),
   * so such a change is refused; one that straightens less (back up) is always taken.
   */
  private static boolean straighter(DeckPlan current, DeckShape shape, boolean stairs) {
    int span = current.span();
    int heightDifference = current.heightDifference();
    BridgeType planType = current.type();
    double now =
        DeckPlanner.straightLength(span, heightDifference, current.shape(), planType, stairs);
    double next = DeckPlanner.straightLength(span, heightDifference, shape, planType, stairs);
    return next > now + STRAIGHT_TOLERANCE;
  }

  /** Takes the new shape unless its deck would need a jump or more straight ramp. */
  private Reshape replan(DeckPlan current, DeckShape shape) {
    if (shape.equals(current.shape())) {
      return Reshape.TAKEN;
    }
    int span = current.span();
    int heightDifference = current.heightDifference();
    BridgeType planType = current.type();
    DeckPlan candidate =
        DeckPlanner.plan(span, heightDifference, shape, planType, materialHasStairs);
    if (candidate.jumpCount() == 0 && !straighter(current, shape, materialHasStairs)) {
      plan = candidate;
      return Reshape.TAKEN;
    }
    if (!materialHasStairs
        && DeckPlanner.plan(span, heightDifference, shape, planType, true).jumpCount() == 0
        && !straighter(current, shape, true)) {
      return Reshape.NEEDS_STAIRS;
    }
    return Reshape.NEEDS_JUMP;
  }
}
