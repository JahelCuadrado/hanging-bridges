package com.einsteinmods.hangingbridges.core;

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

  private DeckPlanner() {}

  /**
   * Shape first offered for a new bridge: the lowest point of a real rope hanging a twelfth of the
   * span below the chord, rounded to the deck's grid and kept between the ends.
   */
  public static DeckShape defaultShape(int span, int heightDifference) {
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
    // Every step climbs at most one half block, and the walk has one step per block of span.
    if (HALVES_PER_BLOCK * Math.abs(heightDifference) > span) {
      return null;
    }
    DeckShape preferred = defaultShape(span, heightDifference);
    for (int depth = preferred.depthHalfBlocks(); depth >= 0; depth--) {
      for (int offset = 0; offset < span; offset++) {
        for (int side = -1; side <= 1; side += 2) {
          int column = preferred.bottomColumn() + side * offset;
          if (column >= 1 && column <= span - 1) {
            DeckShape shape = new DeckShape(depth, column);
            if (plan(span, heightDifference, shape).jumpCount() == 0) {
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
   * Plans the deck between two ends that passed {@link EndsCheck#of}.
   *
   * @param span blocks between the ends along the bridge, {@link EndsCheck#MIN_SPAN} to {@link
   *     EndsCheck#MAX_SPAN}
   * @param heightDifference height of the second end above the first, in blocks
   * @param shape where the lowest point sits and how deep
   */
  public static DeckPlan plan(int span, int heightDifference, DeckShape shape) {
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
    SaggingCurve deck =
        new SaggingCurve(
            span,
            heightDifference,
            shape.bottomColumn(),
            (double) depthHalfBlocks / HALVES_PER_BLOCK);

    int columns = span - 1;
    // Surfaces of the whole walk: first end, every column, second end.
    int[] walk = new int[span + 1];
    walk[span] = heightDifference * HALVES_PER_BLOCK;
    for (int column = 1; column < span; column++) {
      walk[column] = (int) Math.round(deck.heightAt(column) * HALVES_PER_BLOCK);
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
      pieces[column] = pieceFor(surface, stepFromPrevious, stepToNext);
      lowest = Math.min(lowest, surface);
    }

    int jumps = 0;
    for (int step = 0; step < span; step++) {
      if (Math.abs(walk[step + 1] - walk[step]) >= JUMP_STEP_HALF_BLOCKS) {
        jumps++;
      }
    }
    return new DeckPlan(span, heightDifference, shape, surfaces, pieces, jumps, lowest);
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
