package com.einsteinmods.hangingbridges.client;

/** What a right-click with the bridge tool does; Ctrl + scroll cycles through them in order. */
enum ToolMode {
  /** The shovel is a plain shovel: no label, vanilla right-click. The default. */
  OFF,
  MARK_START,
  MARK_END,
  MODIFY;

  private static final ToolMode[] ORDER = values();

  /** The next mode for a scroll step: positive forward, negative backward, wrapping around. */
  ToolMode cycled(int step) {
    return ORDER[Math.floorMod(ordinal() + step, ORDER.length)];
  }
}
