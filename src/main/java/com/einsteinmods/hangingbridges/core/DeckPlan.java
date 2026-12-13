package com.einsteinmods.hangingbridges.core;

import java.util.Arrays;

/**
 * The deck of one bridge, column by column, from the first end to the second.
 *
 * <p>Heights are in half blocks, relative to the walking surface of the first end (the top of the
 * first marked block). Column {@code i} (0-based) stands {@code i + 1} blocks from the first end.
 * Immutable; read by index so per-frame drawing allocates nothing.
 */
public final class DeckPlan {
  private final int span;
  private final int heightDifference;
  private final DeckShape shape;
  private final int[] surfaceHalfHeights;
  private final PieceKind[] pieces;
  private final int jumpCount;
  private final int lowestHalfHeight;

  DeckPlan(
      int span,
      int heightDifference,
      DeckShape shape,
      int[] surfaceHalfHeights,
      PieceKind[] pieces,
      int jumpCount,
      int lowestHalfHeight) {
    this.span = span;
    this.heightDifference = heightDifference;
    this.shape = shape;
    this.surfaceHalfHeights = surfaceHalfHeights.clone();
    this.pieces = pieces.clone();
    this.jumpCount = jumpCount;
    this.lowestHalfHeight = lowestHalfHeight;
  }

  /** Blocks between the two ends along the bridge. */
  public int span() {
    return span;
  }

  /** Height of the second end above the first, in blocks (negative when lower). */
  public int heightDifference() {
    return heightDifference;
  }

  /** Where the lowest point sits and how deep, as asked for (before rounding to the grid). */
  public DeckShape shape() {
    return shape;
  }

  /** Deck columns between the ends ({@code span - 1}). */
  public int columnCount() {
    return surfaceHalfHeights.length;
  }

  /** Walking surface of a column, in half blocks above the first end's surface. */
  public int surfaceHalfHeight(int column) {
    return surfaceHalfHeights[column];
  }

  /**
   * The block a column's piece sits in, in blocks above the first end's block: a bottom slab
   * (surface at a half block) fills the lower half of the block under its surface, a top slab or
   * full block fills the block right under its whole-block surface.
   */
  public int pieceBlockY(int column) {
    // The surface is 1 + halfHeight / 2 blocks over the first end's block; both cases reduce to
    // floor((halfHeight + 1) / 2).
    return Math.floorDiv(surfaceHalfHeights[column] + 1, 2);
  }

  public PieceKind piece(int column) {
    return pieces[column];
  }

  /** Steps of a full block or more along the whole walk, ends included. */
  public int jumpCount() {
    return jumpCount;
  }

  /** Lowest walking surface of the deck, in half blocks above the first end's surface. */
  public int lowestHalfHeight() {
    return lowestHalfHeight;
  }

  @Override
  public String toString() {
    return "DeckPlan[span="
        + span
        + ", heightDifference="
        + heightDifference
        + ", shape="
        + shape
        + ", surfaceHalfHeights="
        + Arrays.toString(surfaceHalfHeights)
        + "]";
  }
}
