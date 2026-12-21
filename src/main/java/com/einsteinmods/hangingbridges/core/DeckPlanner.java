package com.einsteinmods.hangingbridges.core;

import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/** Turns a deck hanging between two marked blocks into slabs and blocks, column by column. */
public final class DeckPlanner {
  /** Deepest bottom offered below the lower end, in half blocks (32 blocks). */
  public static final int MAX_DEPTH_HALF_BLOCKS = 64;

  /** Half blocks per block. */
  private static final int HALVES_PER_BLOCK = 2;

  /**
   * The first shape hangs like a real rope whose gap below the chord is this fraction of the span:
   * a bridge that clearly hangs yet walks easily.
   */
  private static final int SPAN_PER_DEFAULT_SAG_BLOCK = 12;

  /** A step of this many half blocks or more cannot be walked: the player has to jump. */
  private static final int JUMP_STEP_HALF_BLOCKS = 2;

  /** The arch's crown sits this many half blocks under the walking surface (1.5 blocks). */
  static final int ARCH_CROWN_HALF_BLOCKS = 3;

  /** A new arch's feet sit this fraction of the span below its crown (in blocks: span / 4). */
  private static final int SPAN_PER_DEFAULT_ARCH_RISE_BLOCK = 4;

  private static final int[] NO_ARCH = new int[0];

  /**
   * A deck with stairs keeps every surface within this many half blocks (one block) of the curve it
   * follows; a shape it cannot follow that closely still counts its jumps.
   */
  private static final int STAIRS_TOLERANCE_HALF_BLOCKS = 2;

  /** Ways a column can stand in the stairs search: no stairs, or stairs either way. */
  private static final int LEVEL = 0;

  private static final int RISING_TO_END = 1;
  private static final int RISING_TO_START = 2;
  private static final int WAYS = 3;

  private DeckPlanner() {}

  /**
   * Shape first offered for a new bridge: the lowest point of a real rope hanging a twelfth of the
   * span below the chord, rounded to the deck's grid and kept between the ends.
   */
  public static DeckShape defaultShape(int span, int heightDifference) {
    return defaultShape(span, heightDifference, BridgeType.HANGING);
  }

  /**
   * {@link #defaultShape(int, int)} for any type: a humpback rises above its higher end as far as a
   * hanging deck between the same ends would sink below its lower end.
   */
  public static DeckShape defaultShape(int span, int heightDifference, BridgeType type) {
    if (type == BridgeType.ARCH) {
      return new DeckShape(defaultArchRise(span), Math.clamp(span / 2, 1, span - 1));
    }
    heightDifference *= type.heightSign();
    double chordSag = (double) span / SPAN_PER_DEFAULT_SAG_BLOCK;
    Catenary rope = Catenary.through(span, heightDifference, chordSag);
    int bottomColumn = Math.clamp(Math.round(rope.lowestPointX()), 1, span - 1);
    double depth = Math.min(0, heightDifference) - rope.lowestHeight();
    int depthHalfBlocks =
        Math.clamp(Math.round(depth * HALVES_PER_BLOCK), 0, MAX_DEPTH_HALF_BLOCKS);
    return new DeckShape(depthHalfBlocks, bottomColumn);
  }

  /**
   * Shape first offered for a new bridge that never makes the player jump: the {@link
   * #defaultShape} when it walks, otherwise the walkable shape closest to it, preferring a
   * shallower bottom over a moved one.
   *
   * @return null when no deck between these ends can be walked: they are too steep for the span
   */
  public static @Nullable DeckShape walkableShape(int span, int heightDifference) {
    return walkableShape(span, heightDifference, BridgeType.HANGING);
  }

  /** {@link #walkableShape(int, int)} for any type. */
  public static @Nullable DeckShape walkableShape(int span, int heightDifference, BridgeType type) {
    // Every step climbs at most one half block, and the walk has one step per block of span.
    if (HALVES_PER_BLOCK * Math.abs(heightDifference) > span) {
      return null;
    }
    DeckShape preferred = defaultShape(span, heightDifference, type);
    if (type == BridgeType.ARCH) {
      // The straight ramp climbs at most a half block per block when the check above passes:
      // never a jump, whatever the arch.
      return preferred;
    }
    for (int depth = preferred.depthHalfBlocks(); depth >= 0; depth--) {
      for (int offset = 0; offset < span; offset++) {
        for (int side = -1; side <= 1; side += 2) {
          int column = preferred.bottomColumn() + side * offset;
          if (column >= 1 && column <= span - 1) {
            DeckShape shape = new DeckShape(depth, column);
            if (plan(span, heightDifference, shape, type).jumpCount() == 0) {
              return shape;
            }
          }
          if (offset == 0) {
            break;
          }
        }
      }
    }
    return null;
  }

  /**
   * Blocks of a hanging or humpback deck that climb straight instead of curving (see {@link
   * SaggingCurve#straightLength}); always 0 for an arch, whose deck is shaped apart.
   *
   * @param stairs whether the deck may curve as steeply as stairs walk
   */
  public static double straightLength(
      int span, int heightDifference, DeckShape shape, BridgeType type, boolean stairs) {
    if (type == BridgeType.ARCH) {
      return 0.0;
    }
    return curve(span, heightDifference, shape, type, stairs).straightLength();
  }

  /** The curve a hanging deck (or a humpback, mirrored) follows; with stairs it may curve more. */
  private static SaggingCurve curve(
      int span, int heightDifference, DeckShape shape, BridgeType type, boolean stairs) {
    return new SaggingCurve(
        span,
        type.heightSign() * heightDifference,
        shape.bottomColumn(),
        (double) shape.depthHalfBlocks() / HALVES_PER_BLOCK,
        stairs ? SaggingCurve.STAIRS_SLOPE : SaggingCurve.WALKABLE_SLOPE);
  }

  /**
   * Plans the deck between two ends that passed {@link EndsCheck#of}.
   *
   * @param span blocks between the ends along the bridge, {@link EndsCheck#MIN_SPAN} to {@link
   *     EndsCheck#MAX_SPAN}
   * @param heightDifference height of the second end above the first, in blocks
   * @param shape where the lowest point sits and how deep
   */
  public static DeckPlan plan(int span, int heightDifference, DeckShape shape) {
    return plan(span, heightDifference, shape, BridgeType.HANGING);
  }

  /**
   * Plans a deck of any type. For a humpback, {@code shape} reads upside down: its depth is how far
   * the highest point rises above the higher end, its bottom column where that point sits.
   */
  public static DeckPlan plan(int span, int heightDifference, DeckShape shape, BridgeType type) {
    return plan(span, heightDifference, shape, type, false);
  }

  /**
   * {@link #plan(int, int, DeckShape, BridgeType)}, optionally with stairs: when slabs alone would
   * make the player jump, the deck takes the walkable one closest to its curve that climbs a whole
   * block with stairs where it must (on an arch, only the deck: the arch follows it as before). A
   * deck that walks on slabs is the same either way.
   *
   * @param stairs whether the deck's material has stairs
   */
  public static DeckPlan plan(
      int span, int heightDifference, DeckShape shape, BridgeType type, boolean stairs) {
    if (span < EndsCheck.MIN_SPAN || span > EndsCheck.MAX_SPAN) {
      throw new IllegalArgumentException("span out of range: " + span);
    }
    if (Math.abs(heightDifference) > EndsCheck.MAX_HEIGHT_DIFFERENCE) {
      throw new IllegalArgumentException("heightDifference out of range: " + heightDifference);
    }
    int depthHalfBlocks = shape.depthHalfBlocks();
    if (depthHalfBlocks < 0 || depthHalfBlocks > MAX_DEPTH_HALF_BLOCKS) {
      throw new IllegalArgumentException("depth out of range: " + depthHalfBlocks);
    }
    if (shape.bottomColumn() < 1 || shape.bottomColumn() > span - 1) {
      throw new IllegalArgumentException("bottomColumn out of range: " + shape.bottomColumn());
    }
    int deckRise = shape.deckRiseHalfBlocks();
    if (deckRise < 0
        || deckRise > MAX_DEPTH_HALF_BLOCKS
        || (deckRise > 0 && type != BridgeType.ARCH)) {
      throw new IllegalArgumentException("deckRise out of range: " + deckRise);
    }
    if (type == BridgeType.ARCH) {
      return planArch(span, heightDifference, shape, stairs);
    }
    int sign = type.heightSign();
    // A humpback is the hanging deck between mirrored ends, flipped; rounding before the flip keeps
    // the two exact mirrors of each other.
    SaggingCurve deck = curve(span, heightDifference, shape, type, stairs);

    int columns = span - 1;
    // Surfaces of the whole walk: first end, every column, second end.
    int[] walk = new int[span + 1];
    walk[span] = heightDifference * HALVES_PER_BLOCK;
    for (int column = 1; column < span; column++) {
      walk[column] = sign * (int) Math.round(deck.heightAt(column) * HALVES_PER_BLOCK);
    }
    int jumps = jumpCount(walk);
    int @Nullable [] ways = null;
    if (stairs && jumps > 0) {
      double[] target = new double[span + 1];
      for (int column = 1; column < span; column++) {
        target[column] = sign * deck.heightAt(column) * HALVES_PER_BLOCK;
      }
      ways = stairsWalk(walk, target);
      if (ways != null) {
        jumps = 0;
      }
    }

    int[] surfaces = new int[columns];
    PieceKind[] pieces = new PieceKind[columns];
    int lowest = Math.min(0, walk[span]);
    for (int column = 0; column < columns; column++) {
      int walkIndex = column + 1;
      int surface = walk[walkIndex];
      int stepFromPrevious = surface - walk[walkIndex - 1];
      int stepToNext = walk[walkIndex + 1] - surface;
      surfaces[column] = surface;
      PieceKind stairsPiece = ways == null ? null : stairsPiece(ways[walkIndex]);
      pieces[column] =
          stairsPiece != null ? stairsPiece : pieceFor(surface, stepFromPrevious, stepToNext);
      lowest = Math.min(lowest, surface);
    }

    return new DeckPlan(
        span, heightDifference, shape, type, surfaces, pieces, jumps, lowest, NO_ARCH);
  }

  /**
   * Finds the walkable deck with stairs closest to the curve (least sum of squared distances, each
   * surface within {@link #STAIRS_TOLERANCE_HALF_BLOCKS}), column by column over every height and
   * way each column can take: at most 5 heights and 3 ways a column, so 128 columns cost about 30
   * 000 checks. Stairs stand only between whole-block surfaces one block apart, on the higher
   * column, whose other neighbour may not also sit a block lower; the ends are never stairs.
   *
   * @param walk the slabs-only walk, ends included; overwritten with the found surfaces
   * @param target the unrounded curve at each walk index, in half blocks (the ends are not read)
   * @return each walk index's way ({@link #LEVEL} at the ends), or null when no such deck exists
   */
  private static int @Nullable [] stairsWalk(int[] walk, double[] target) {
    int span = walk.length - 1;
    int candidates = 2 * STAIRS_TOLERANCE_HALF_BLOCKS + 1;
    int states = candidates * WAYS;
    // Heights tried at each walk index: lowest[index] + k for k in [0, count[index]).
    int[] lowestHeight = new int[span + 1];
    int[] count = new int[span + 1];
    lowestHeight[0] = walk[0];
    count[0] = 1;
    lowestHeight[span] = walk[span];
    count[span] = 1;
    for (int index = 1; index < span; index++) {
      lowestHeight[index] = (int) Math.ceil(target[index] - STAIRS_TOLERANCE_HALF_BLOCKS);
      count[index] =
          (int) Math.floor(target[index] + STAIRS_TOLERANCE_HALF_BLOCKS) - lowestHeight[index] + 1;
    }
    double[][] cost = new double[span + 1][states];
    int[][] previous = new int[span + 1][states];
    for (double[] row : cost) {
      Arrays.fill(row, Double.POSITIVE_INFINITY);
    }
    cost[0][LEVEL] = 0.0;
    for (int index = 1; index <= span; index++) {
      boolean end = index == span;
      for (int k = 0; k < count[index]; k++) {
        int height = lowestHeight[index] + k;
        double distance = height - target[index];
        for (int way = 0; way < (end ? 1 : WAYS); way++) {
          int state = k * WAYS + way;
          for (int previousK = 0; previousK < count[index - 1]; previousK++) {
            int previousHeight = lowestHeight[index - 1] + previousK;
            for (int previousWay = 0; previousWay < WAYS; previousWay++) {
              int previousState = previousK * WAYS + previousWay;
              double total = cost[index - 1][previousState] + distance * distance;
              if (total < cost[index][state]
                  && walksOnto(previousHeight, previousWay, height, way)) {
                cost[index][state] = total;
                previous[index][state] = previousState;
              }
            }
          }
        }
      }
    }
    if (cost[span][LEVEL] == Double.POSITIVE_INFINITY) {
      return null;
    }
    int[] ways = new int[span + 1];
    int state = LEVEL;
    for (int index = span; index > 0; index--) {
      walk[index] = lowestHeight[index] + state / WAYS;
      ways[index] = state % WAYS;
      state = previous[index][state];
    }
    return ways;
  }

  /** The stairs piece for a way found by {@link #stairsWalk}, or null for {@link #LEVEL}. */
  private static @Nullable PieceKind stairsPiece(int way) {
    return switch (way) {
      case RISING_TO_END -> PieceKind.STAIRS_RISING_TO_END;
      case RISING_TO_START -> PieceKind.STAIRS_RISING_TO_START;
      default -> null;
    };
  }

  /**
   * Whether the player walks from one surface to the next, given the way each column stands: steps
   * of half a block, or of a whole block between whole-block surfaces onto stairs whose lower step
   * faces the lower side.
   */
  private static boolean walksOnto(int fromHeight, int fromWay, int toHeight, int toWay) {
    int step = toHeight - fromHeight;
    boolean wholeBlocks =
        Math.floorMod(fromHeight, HALVES_PER_BLOCK) == 0
            && Math.floorMod(toHeight, HALVES_PER_BLOCK) == 0;
    boolean climbsOntoStairs = step == HALVES_PER_BLOCK && wholeBlocks;
    boolean dropsOffStairs = step == -HALVES_PER_BLOCK && wholeBlocks;
    if (toWay == RISING_TO_END && !climbsOntoStairs) {
      return false;
    }
    if (fromWay == RISING_TO_START && !dropsOffStairs) {
      return false;
    }
    if (Math.abs(step) < JUMP_STEP_HALF_BLOCKS) {
      return true;
    }
    return (climbsOntoStairs && toWay == RISING_TO_END)
        || (dropsOffStairs && fromWay == RISING_TO_START);
  }

  /** A new arch's feet below its crown, in half blocks: span / 4 blocks. */
  private static int defaultArchRise(int span) {
    return Math.clamp(
        HALVES_PER_BLOCK * span / SPAN_PER_DEFAULT_ARCH_RISE_BLOCK, 0, MAX_DEPTH_HALF_BLOCKS);
  }

  /**
   * One straight ramp from end to end (level when the ends are; chosen by the user, 2026-12-17,
   * over a level middle with a ramp at each end), curved up by {@link DeckShape#deckRiseHalfBlocks}
   * at the crown, on solid fill down to an arch: two half parabolas meeting level at the crown
   * ({@code shape.bottomColumn()}), {@link #ARCH_CROWN_HALF_BLOCKS} under the deck, whose feet at
   * the ends sit {@code shape.depthHalfBlocks()} below that, whatever the curve. The arch follows
   * the deck, so the fill never runs out above it. With {@code stairs}, a curve too steep for slabs
   * climbs on stairs ({@link #plan(int, int, DeckShape, BridgeType, boolean)}).
   */
  private static DeckPlan planArch(
      int span, int heightDifference, DeckShape shape, boolean stairs) {
    int endSurface = heightDifference * HALVES_PER_BLOCK;
    int[] walk = new int[span + 1];
    double[] target = new double[span + 1];
    int crown = shape.bottomColumn();
    int deckRise = shape.deckRiseHalfBlocks();
    for (int distance = 0; distance <= span; distance++) {
      // The line between the ends plus an optional curve up (a parabola peaking at the crown, 0
      // at both ends), rounded once to the nearest half block: rounding the two apart can stack
      // into a jump. With no curve, |endSurface| <= span keeps steps <= 1.
      double fromCrown = (distance - crown) / (double) (distance <= crown ? crown : span - crown);
      double line = (double) endSurface * distance / span;
      target[distance] = line + deckRise * (1 - fromCrown * fromCrown);
      walk[distance] = (int) Math.floor(target[distance] + 0.5);
    }
    int jumps = jumpCount(walk);
    int @Nullable [] ways = null;
    if (stairs && jumps > 0) {
      ways = stairsWalk(walk, target);
      if (ways != null) {
        jumps = 0;
      }
    }
    int columns = span - 1;
    // The feet sit the same depth below the ramp whatever the curve: the two are steered apart
    // (user's choice, 2026-12-18).
    int rise = shape.depthHalfBlocks();
    int[] surfaces = new int[columns];
    PieceKind[] pieces = new PieceKind[columns];
    int[] archBottoms = new int[columns];
    int lowest = Math.min(0, walk[span]);
    for (int column = 0; column < columns; column++) {
      int distance = column + 1;
      int surface = walk[distance];
      double sideLength = distance <= crown ? crown : span - crown;
      double fromCrown = (distance - crown) / sideLength;
      surfaces[column] = surface;
      // Fill fills the lower half of a whole-block surface's block: no top slab.
      PieceKind stairsPiece = ways == null ? null : stairsPiece(ways[distance]);
      pieces[column] =
          stairsPiece != null
              ? stairsPiece
              : Math.floorMod(surface, HALVES_PER_BLOCK) != 0
                  ? PieceKind.BOTTOM_SLAB
                  : PieceKind.FULL_BLOCK;
      archBottoms[column] =
          surface - ARCH_CROWN_HALF_BLOCKS - (int) Math.round(rise * fromCrown * fromCrown);
      lowest = Math.min(lowest, surface);
    }
    return new DeckPlan(
        span,
        heightDifference,
        shape,
        BridgeType.ARCH,
        surfaces,
        pieces,
        jumps,
        lowest,
        archBottoms);
  }

  /** Steps of a full block or more along a walk of surfaces, ends included. */
  private static int jumpCount(int[] walk) {
    int jumps = 0;
    for (int step = 0; step + 1 < walk.length; step++) {
      if (Math.abs(walk[step + 1] - walk[step]) >= JUMP_STEP_HALF_BLOCKS) {
        jumps++;
      }
    }
    return jumps;
  }

  /**
   * A half-block surface is a bottom slab; a whole-block surface is a top slab, or a full block
   * when a neighbour sits a block or more below it (a top slab there would leave a hole).
   */
  private static PieceKind pieceFor(int surface, int stepFromPrevious, int stepToNext) {
    if (Math.floorMod(surface, HALVES_PER_BLOCK) != 0) {
      return PieceKind.BOTTOM_SLAB;
    }
    boolean neighbourBlockBelow =
        stepFromPrevious >= JUMP_STEP_HALF_BLOCKS || stepToNext <= -JUMP_STEP_HALF_BLOCKS;
    return neighbourBlockBelow ? PieceKind.FULL_BLOCK : PieceKind.TOP_SLAB;
  }
}
