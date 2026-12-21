package com.einsteinmods.hangingbridges.core;

/**
 * A deck hanging between two ends, with its lowest point placed freely: two sides that meet with a
 * level tangent at the bottom, one rising to each end. Unlike a single rope (see {@link Catenary}),
 * where and how deep the bottom sits are independent, so the player can steer each one.
 *
 * <p>Each side is a half parabola while its slope at the end stays within the deck's steepest
 * walkable slope ({@link #WALKABLE_SLOPE} on slabs, {@link #STAIRS_SLOPE} with stairs). Deeper, the
 * slope grows linearly from the bottom up to that limit and then climbs straight to the end, so the
 * deck sinks further while every step stays walkable; at least the inner {@link
 * #MIN_CURVED_FRACTION} of each side stays curved, so the bottom never turns into a sharp V. A side
 * too steep even for that climbs at a steeper slope, which the planner reports as jumps.
 *
 * <p>{@code y(x)} for {@code x} in {@code [0, span]}, with {@code y(0) = 0} and {@code y(span) =
 * heightDifference}; the bottom is {@code depth} below the lower end.
 */
public final class SaggingCurve {
  /** Steepest slope a player walks without jumping: half a block (one slab) per block. */
  static final double WALKABLE_SLOPE = 0.5;

  /** Steepest slope with stairs: a whole block per block. */
  static final double STAIRS_SLOPE = 1.0;

  /** Share of each side, from the bottom, that stays curved however deep the deck hangs. */
  static final double MIN_CURVED_FRACTION = 0.25;

  private final double span;
  private final double heightDifference;
  private final double bottomX;
  private final double bottomHeight;
  private final Side firstSide;
  private final Side secondSide;

  /**
   * @param span horizontal distance between the ends, positive
   * @param heightDifference height of the second end above the first (negative when lower)
   * @param bottomX horizontal position of the lowest point, strictly between the ends
   * @param depth how far the lowest point sits below the lower end, zero or positive
   */
  public SaggingCurve(double span, double heightDifference, double bottomX, double depth) {
    this(span, heightDifference, bottomX, depth, WALKABLE_SLOPE);
  }

  /**
   * A deck whose sides stay curved up to {@code maxSlope} at the ends.
   *
   * @param maxSlope steepest slope the deck walks: {@link #WALKABLE_SLOPE} or {@link #STAIRS_SLOPE}
   */
  public SaggingCurve(
      double span, double heightDifference, double bottomX, double depth, double maxSlope) {
    if (!(span > 0.0) || !Double.isFinite(span)) {
      throw new IllegalArgumentException("span must be positive: " + span);
    }
    if (!(bottomX > 0.0 && bottomX < span)) {
      throw new IllegalArgumentException("bottomX must lie between the ends: " + bottomX);
    }
    if (!(depth >= 0.0) || !Double.isFinite(depth) || !Double.isFinite(heightDifference)) {
      throw new IllegalArgumentException("depth must be zero or positive: " + depth);
    }
    this.span = span;
    this.heightDifference = heightDifference;
    this.bottomX = bottomX;
    this.bottomHeight = Math.min(0.0, heightDifference) - depth;
    this.firstSide = Side.of(bottomX, -bottomHeight, maxSlope);
    this.secondSide = Side.of(span - bottomX, heightDifference - bottomHeight, maxSlope);
  }

  /** Height of the deck at {@code x}, relative to the first end. */
  public double heightAt(double x) {
    if (x <= bottomX) {
      return bottomHeight + firstSide.riseAt(bottomX - x);
    }
    return bottomHeight + secondSide.riseAt(x - bottomX);
  }

  /**
   * Blocks of both sides that climb straight instead of curving: 0 while the whole deck curves,
   * more the deeper it hangs past what its slope allows.
   */
  public double straightLength() {
    return firstSide.straightLength() + secondSide.straightLength();
  }

  /** Height of the lowest point, relative to the first end. */
  public double bottomHeight() {
    return bottomHeight;
  }

  /**
   * One side, from the bottom ({@code distance} 0) to its end: the slope grows linearly from 0 to
   * {@code endSlope} over {@code curvedLength}, then stays at {@code endSlope}. Its rise is {@code
   * endSlope * (length - curvedLength / 2)}.
   */
  private record Side(double length, double curvedLength, double endSlope) {
    static Side of(double length, double rise, double maxSlope) {
      double curvedLength =
          Math.clamp(2.0 * (length - rise / maxSlope), MIN_CURVED_FRACTION * length, length);
      return new Side(length, curvedLength, rise / (length - curvedLength / 2.0));
    }

    double straightLength() {
      return length - curvedLength;
    }

    double riseAt(double distance) {
      if (distance <= curvedLength) {
        return endSlope * distance * distance / (2.0 * curvedLength);
      }
      return endSlope * (distance - curvedLength / 2.0);
    }
  }
}
