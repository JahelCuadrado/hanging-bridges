package com.einsteinmods.hangingbridges.core;

/**
 * Where the lowest point of a deck sits and how deep: the two values the player steers.
 *
 * @param depthHalfBlocks half blocks the lowest point sits below the lower end, 0 to {@link
 *     DeckPlanner#MAX_DEPTH_HALF_BLOCKS}
 * @param bottomColumn blocks from the first end to the lowest point, 1 to {@code span - 1}
 */
public record DeckShape(int depthHalfBlocks, int bottomColumn) {}
