package com.einsteinmods.hangingbridges.core;

/**
 * What became of a request to reshape the deck ({@link PlanSession#adjustDepth}, {@link
 * PlanSession#moveBottom}).
 */
public enum Reshape {
  /** There is no plan to reshape. */
  NO_PLAN,
  /** The new shape was taken, or it was already the current one. */
  TAKEN,
  /** Not taken: the deck would need a jump. */
  NEEDS_JUMP,
  /** Not taken: the deck would walk with stairs, but the chosen material has none. */
  NEEDS_STAIRS
}
