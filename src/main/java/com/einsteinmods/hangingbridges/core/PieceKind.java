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
  FULL_BLOCK
}
