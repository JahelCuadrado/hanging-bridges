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
  private final BridgeType type;
  private final int[] surfaceHalfHeights;
  private final PieceKind[] pieces;
  private final int jumpCount;
  private final int lowestHalfHeight;
  private final int[] archBottomHalfHeights;
  private final boolean hasStairs;

  DeckPlan(
      int span,
      int heightDifference,
      DeckShape shape,
      BridgeType type,
      int[] surfaceHalfHeights,
      PieceKind[] pieces,
      int jumpCount,
      int lowestHalfHeight,
      int[] archBottomHalfHeights) {
    this.span = span;
    this.heightDifference = heightDifference;
    this.shape = shape;
    this.type = type;
    this.surfaceHalfHeights = surfaceHalfHeights.clone();
    this.pieces = pieces.clone();
    this.jumpCount = jumpCount;
    this.lowestHalfHeight = lowestHalfHeight;
    this.archBottomHalfHeights = archBottomHalfHeights.clone();
    boolean stairs = false;
    for (PieceKind piece : pieces) {
      stairs |= piece.isStairs();
    }
    this.hasStairs = stairs;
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

  /** The kind of bridge this deck belongs to. */
  public BridgeType type() {
    return type;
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
   * full block or stairs fill the block right under its whole-block surface.
   */
  public int pieceBlockY(int column) {
    // The surface is 1 + halfHeight / 2 blocks over the first end's block; both cases reduce to
    // floor((halfHeight + 1) / 2).
    return Math.floorDiv(surfaceHalfHeights[column] + 1, 2);
  }

  public PieceKind piece(int column) {
    return pieces[column];
  }

  /** Whether any column is stairs: the deck then needs a material that has them. */
  public boolean hasStairs() {
    return hasStairs;
  }

  /** Steps of a full block or more along the whole walk, ends included. */
  public int jumpCount() {
    return jumpCount;
  }

  /** Lowest walking surface of the deck, in half blocks above the first end's surface. */
  public int lowestHalfHeight() {
    return lowestHalfHeight;
  }

  /**
   * Whether solid fill on an arch holds the deck up (one value per column), see {@link
   * #archBottomHalfHeight}.
   */
  public boolean hasArch() {
    return archBottomHalfHeights.length != 0;
  }

  /**
   * Underside of the arch below a column, in half blocks above the first end's surface: the fill
   * runs from here up to the block under the column's piece ({@link #pieceBlockY}). Only with
   * {@link #hasArch()}.
   */
  public int archBottomHalfHeight(int column) {
    return archBottomHalfHeights[column];
  }

  @Override
  public String toString() {
    return "DeckPlan[span="
        + span
        + ", heightDifference="
        + heightDifference
        + ", shape="
        + shape
        + ", type="
        + type
        + ", surfaceHalfHeights="
        + Arrays.toString(surfaceHalfHeights)
        + (hasStairs ? ", pieces=" + Arrays.toString(pieces) : "")
        + (hasArch() ? ", archBottomHalfHeights=" + Arrays.toString(archBottomHalfHeights) : "")
        + "]";
  }
}
