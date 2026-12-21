package com.einsteinmods.hangingbridges.core;

/** The kind of bridge being planned, chosen in the edit panel. */
public enum BridgeType {
  /** The deck hangs between the ends, its lowest point below the lower end. */
  HANGING(1),
  /**
   * The deck arches over the gap, its highest point above the higher end: a hanging deck flipped.
   */
  HUMPBACK(-1),
  /**
   * A straight deck from end to end resting on solid fill over an arch below it. Its shape reads as
   * the arch's: depth is how far the feet sit below the crown, bottom column where the crown is.
   */
  ARCH(1);

  private static final BridgeType[] ORDER = values();

  private final int heightSign;

  BridgeType(int heightSign) {
    this.heightSign = heightSign;
  }

  /**
   * 1 when the deck's middle sits below the ends, -1 when above. The planner builds a hanging curve
   * between ends {@code heightSign * heightDifference} apart and multiplies its heights by this.
   * For an arch, 1: a deeper shape lowers its feet.
   */
  public int heightSign() {
    return heightSign;
  }

  /** The type after this one in the panel's cycle. */
  public BridgeType next() {
    return ORDER[(ordinal() + 1) % ORDER.length];
  }
}
