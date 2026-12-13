package com.einsteinmods.hangingbridges.core;

/**
 * A hanging rope between two points: {@code y(x)} for {@code x} in {@code [0, span]}, with {@code
 * y(0) = 0} and {@code y(span) = heightDifference}.
 *
 * <p>The shape is a catenary {@code y = a·cosh((x − m)/a) + c}. Its depth is given as the sag: the
 * largest vertical gap between the straight line joining both ends (the chord) and the rope. Sag 0
 * is the chord itself. With ends at different heights the lowest point moves toward the lower end,
 * or past it when the rope is taut (the rope then only descends).
 */
public final class Catenary {
  /** Bisection steps on {@code log(a)}: the bracket spans ~e^25, so 80 halvings reach ~1e-22. */
  private static final int SOLVER_ITERATIONS = 80;

  /** Largest {@code span / (2a)}: keeps every {@code sinh}/{@code cosh} far below overflow. */
  private static final double MAX_HALF_SPAN_OVER_A = 300.0;

  /** Smallest {@code span / a} tried: a sag below ~span/10^9 blocks, flat for any build. */
  private static final double MIN_SPAN_OVER_A = 1.0e-9;

  private final double span;
  private final double heightDifference;
  private final boolean straight;
  private final double a;
  private final double vertexX;

  private Catenary(
      double span, double heightDifference, boolean straight, double a, double vertexX) {
    this.span = span;
    this.heightDifference = heightDifference;
    this.straight = straight;
    this.a = a;
    this.vertexX = vertexX;
  }

  /**
   * Solves the rope through {@code (0, 0)} and {@code (span, heightDifference)} hanging {@code sag}
   * below its chord.
   *
   * @param span horizontal distance between the ends, positive
   * @param heightDifference height of the second end above the first (negative when lower)
   * @param sag largest vertical gap between chord and rope, zero or positive
   */
  public static Catenary through(double span, double heightDifference, double sag) {
    if (!(span > 0.0) || !Double.isFinite(span)) {
      throw new IllegalArgumentException("span must be positive: " + span);
    }
    if (!Double.isFinite(heightDifference)) {
      throw new IllegalArgumentException("heightDifference must be finite: " + heightDifference);
    }
    if (!(sag >= 0.0) || !Double.isFinite(sag)) {
      throw new IllegalArgumentException("sag must be zero or positive: " + sag);
    }
    if (sag == 0.0) {
      return new Catenary(span, heightDifference, true, Double.POSITIVE_INFINITY, span / 2.0);
    }
    // Sag falls monotonically as a grows: bisect on log(a) between a deep V and a near-straight
    // line.
    double logLow = Math.log(span / (2.0 * MAX_HALF_SPAN_OVER_A));
    double logHigh = Math.log(span / MIN_SPAN_OVER_A);
    for (int iteration = 0; iteration < SOLVER_ITERATIONS; iteration++) {
      double logMiddle = 0.5 * (logLow + logHigh);
      double middleA = Math.exp(logMiddle);
      if (sagFor(span, heightDifference, middleA) > sag) {
        logLow = logMiddle;
      } else {
        logHigh = logMiddle;
      }
    }
    double solvedA = Math.exp(0.5 * (logLow + logHigh));
    return new Catenary(
        span, heightDifference, false, solvedA, vertexX(span, heightDifference, solvedA));
  }

  /** Height of the rope at {@code x}, relative to the first end. */
  public double heightAt(double x) {
    if (straight) {
      return heightDifference * x / span;
    }
    return heightAt(a, vertexX, x);
  }

  /**
   * Horizontal position of the lowest point, clamped to the span (an end when the rope is taut).
   */
  public double lowestPointX() {
    if (straight) {
      return heightDifference >= 0.0 ? 0.0 : span;
    }
    return Math.clamp(vertexX, 0.0, span);
  }

  /** Height of the lowest point, relative to the first end. */
  public double lowestHeight() {
    return heightAt(lowestPointX());
  }

  public double span() {
    return span;
  }

  public double heightDifference() {
    return heightDifference;
  }

  /**
   * Horizontal position of the vertex for parameter {@code a}, from {@code Δ = 2a·sinh((L/2 −
   * m)/a)·sinh(L/(2a))}.
   */
  private static double vertexX(double span, double heightDifference, double a) {
    double halfSpanSinh = Math.sinh(span / (2.0 * a));
    return span / 2.0 - a * asinh(heightDifference / (2.0 * a * halfSpanSinh));
  }

  /**
   * {@code a·(cosh((x − m)/a) − cosh(m/a))}, written as a product of sines so near-straight ropes
   * (huge {@code a}) keep their precision.
   */
  private static double heightAt(double a, double vertexX, double x) {
    return 2.0 * a * Math.sinh((x - 2.0 * vertexX) / (2.0 * a)) * Math.sinh(x / (2.0 * a));
  }

  /**
   * Largest chord-to-rope gap for parameter {@code a}, found where the rope's slope equals the
   * chord's.
   */
  private static double sagFor(double span, double heightDifference, double a) {
    double vertexX = vertexX(span, heightDifference, a);
    double chordSlope = heightDifference / span;
    double tangentX = vertexX + a * asinh(chordSlope);
    return chordSlope * tangentX - heightAt(a, vertexX, tangentX);
  }

  /** {@code asinh}, stable for large and negative arguments. */
  private static double asinh(double value) {
    double magnitude = Math.abs(value);
    double squared = magnitude * magnitude;
    double result = Math.log1p(magnitude + squared / (1.0 + Math.sqrt(squared + 1.0)));
    return Math.copySign(result, value);
  }
}
