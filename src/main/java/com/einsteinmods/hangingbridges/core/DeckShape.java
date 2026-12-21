package com.einsteinmods.hangingbridges.core;

/**
 * Where the lowest point of a deck sits and how deep: the values the player steers.
 *
 * @param depthHalfBlocks half blocks the lowest point sits below the lower end, 0 to {@link
 *     DeckPlanner#MAX_DEPTH_HALF_BLOCKS}
 * @param bottomColumn blocks from the first end to the lowest point, 1 to {@code span - 1}
 * @param deckRiseHalfBlocks arch only: half blocks the deck's middle rises above the straight ramp,
 *     steered apart from the arch's depth; 0 otherwise
 */
public record DeckShape(int depthHalfBlocks, int bottomColumn, int deckRiseHalfBlocks) {
  /** A shape with a straight (or hanging) deck: no rise above the ramp. */
  public DeckShape(int depthHalfBlocks, int bottomColumn) {
    this(depthHalfBlocks, bottomColumn, 0);
  }
}
