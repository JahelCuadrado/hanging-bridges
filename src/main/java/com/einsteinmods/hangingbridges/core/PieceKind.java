package com.einsteinmods.hangingbridges.core;

/** What to place in one deck column, chosen from the height of its walking surface. */
public enum PieceKind {
  /** Surface at a half block: a slab in the lower half of the block. */
  BOTTOM_SLAB,
  /** Surface at a whole block: a slab in the upper half of the block. */
  TOP_SLAB,
  /**
   * Surface at a whole block, a full block or more above a neighbour: a full block, so the deck
   * shows no hole at that step.
   */
  FULL_BLOCK,
  /**
   * Surface at a whole block, one block above the column before it (toward the first end): stairs
   * whose back faces the second end, so walking toward that end climbs them.
   */
  STAIRS_RISING_TO_END,
  /**
   * Surface at a whole block, one block above the column after it (toward the second end): stairs
   * whose back faces the first end.
   */
  STAIRS_RISING_TO_START;

  /** Whether this piece is stairs, either way. */
  public boolean isStairs() {
    return this == STAIRS_RISING_TO_END || this == STAIRS_RISING_TO_START;
  }
}
