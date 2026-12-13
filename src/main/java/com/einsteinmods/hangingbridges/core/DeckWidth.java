package com.einsteinmods.hangingbridges.core;

/**
 * How many rows the deck has on each side of the marked line. Rows are counted sideways from the
 * marked line, positive to the right when looking from the start to the end; row 0 is the marked
 * line, always part of the deck.
 *
 * @param leftRows rows to the left of the marked line, zero or more
 * @param rightRows rows to the right of the marked line, zero or more
 */
public record DeckWidth(int leftRows, int rightRows) {
  /** A one-block deck along the marked line. */
  public static final DeckWidth SINGLE = new DeckWidth(0, 0);

  public DeckWidth {
    if (leftRows < 0 || rightRows < 0) {
      throw new IllegalArgumentException("negative rows: " + leftRows + ", " + rightRows);
    }
  }

  /** Rows side by side, the marked line included. */
  public int blocks() {
    return leftRows + rightRows + 1;
  }

  /** The leftmost row (zero or negative). */
  public int firstRow() {
    return -leftRows;
  }

  /** The rightmost row (zero or positive). */
  public int lastRow() {
    return rightRows;
  }

  /** This width with {@code delta} rows more (or fewer) on the left, never below zero. */
  public DeckWidth widenedLeft(int delta) {
    return new DeckWidth(clampRows(leftRows, delta), rightRows);
  }

  /** This width with {@code delta} rows more (or fewer) on the right, never below zero. */
  public DeckWidth widenedRight(int delta) {
    return new DeckWidth(leftRows, clampRows(rightRows, delta));
  }

  /** Keeps {@link #blocks} within {@code int}: at most {@code Integer.MAX_VALUE - 1} side rows. */
  private int clampRows(int rows, int delta) {
    long otherRows = (long) leftRows + rightRows - rows;
    long maxRows = Integer.MAX_VALUE - 1L - otherRows;
    return (int) Math.clamp((long) rows + delta, 0L, maxRows);
  }
}
