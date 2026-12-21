package com.einsteinmods.hangingbridges.core;

/**
 * How far a diagonal deck's centre line has drifted sideways, column by column.
 *
 * <p>A bridge runs one block per column along its long axis (X or Z); the ends may also be apart
 * along the other axis, the "lateral" offset. The drift is spread evenly over the deck columns, so
 * column {@code d} (1-based distance) covers every row between {@link #shift}{@code (d - 1)} and
 * {@code shift(d)}: each column touches the next one by a side, the first one touches the start
 * block and the last one the end block, and walking from column to column is always one block along
 * the long axis, as on a straight bridge.
 */
public final class DeckSkew {
  private DeckSkew() {}

  /**
   * Sideways drift of the centre line at a distance from the first end, rounded to whole rows.
   *
   * @param lateral rows from the first end to the second, sideways (positive to the right)
   * @param span blocks between the ends along the long axis, at least {@link EndsCheck#MIN_SPAN}
   * @param distance 0 (the first end) to {@code span} (the second end)
   * @return 0 at the first end, {@code lateral} from the last column on
   */
  public static int shift(int lateral, int span, int distance) {
    int columns = span - 1;
    if (distance >= columns) {
      return lateral;
    }
    // Round lateral * distance / columns half up, in integers.
    return Math.floorDiv(2 * lateral * distance + columns, 2 * columns);
  }
}
