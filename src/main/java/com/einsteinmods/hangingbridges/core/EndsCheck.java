package com.einsteinmods.hangingbridges.core;

/** Whether two marked blocks can be the ends of a bridge, and why not. */
public enum EndsCheck {
  VALID,
  /** An end was marked before the start. */
  NO_START,
  /** Both ends in the same column. */
  SAME_COLUMN,
  /**
   * Fewer than {@link #MIN_SPAN} blocks apart along the longer axis: no deck column between them.
   */
  TOO_SHORT,
  /** More than {@link #MAX_SPAN} blocks apart, measured straight across (diagonals included). */
  TOO_LONG,
  /**
   * More than {@link #MAX_HEIGHT_DIFFERENCE} blocks of height between the ends, or too much for the
   * span to walk without jumping ({@link DeckPlanner#walkableShape}).
   */
  TOO_STEEP;

  /** Shortest span (along the longer axis) with at least one deck column between the ends. */
  public static final int MIN_SPAN = 2;

  /**
   * Longest straight-line distance between the ends: bounds the plan's size and the boxes drawn per
   * frame (one per column, so at most this many on a diagonal too).
   */
  public static final int MAX_SPAN = 128;

  /** Largest height difference between the ends. */
  public static final int MAX_HEIGHT_DIFFERENCE = 64;

  /**
   * Checks the offset from the first end to the second.
   *
   * @param deltaX blocks from the first end to the second along X
   * @param deltaY blocks from the first end to the second along Y
   * @param deltaZ blocks from the first end to the second along Z
   */
  public static EndsCheck of(int deltaX, int deltaY, int deltaZ) {
    if (deltaX == 0 && deltaZ == 0) {
      return SAME_COLUMN;
    }
    if (span(deltaX, deltaZ) < MIN_SPAN) {
      return TOO_SHORT;
    }
    if ((long) deltaX * deltaX + (long) deltaZ * deltaZ > (long) MAX_SPAN * MAX_SPAN) {
      return TOO_LONG;
    }
    if (Math.abs(deltaY) > MAX_HEIGHT_DIFFERENCE) {
      return TOO_STEEP;
    }
    return VALID;
  }

  /**
   * Blocks between the ends along the longer axis: one deck column each, ends excluded, plus one.
   */
  public static int span(int deltaX, int deltaZ) {
    return Math.max(Math.abs(deltaX), Math.abs(deltaZ));
  }
}
