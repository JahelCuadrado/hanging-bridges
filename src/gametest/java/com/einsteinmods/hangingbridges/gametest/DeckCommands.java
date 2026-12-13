package com.einsteinmods.hangingbridges.gametest;

import com.einsteinmods.hangingbridges.client.HangingBridgesClient;
import com.einsteinmods.hangingbridges.core.DeckPlan;
import com.einsteinmods.hangingbridges.core.PieceKind;
import com.einsteinmods.hangingbridges.core.PlanSession;
import java.util.ArrayList;
import java.util.List;

/** Builds the live plan in the world, as a player following the outlines would. Client thread. */
final class DeckCommands {
  private DeckCommands() {}

  /**
   * {@code fill} commands placing the first {@code columns} planned pieces in the given wood, the
   * deck {@code 2 * halfWidth + 1} blocks wide across the bridge.
   */
  static List<String> build(String wood, int columns, int halfWidth) {
    PlanSession session = HangingBridgesClient.session();
    DeckPlan plan = session.plan();
    if (plan == null) {
      throw new AssertionError("no plan to build");
    }
    // Across the bridge: Z for a bridge along X, X for one along Z.
    int acrossX = session.stepZ() != 0 ? halfWidth : 0;
    int acrossZ = session.stepX() != 0 ? halfWidth : 0;
    List<String> commands = new ArrayList<>();
    int startSurfaceHalves = 2 * (session.startY() + 1);
    for (int column = 0; column < Math.min(columns, plan.columnCount()); column++) {
      int distance = column + 1;
      int x = session.startX() + session.stepX() * distance;
      int z = session.startZ() + session.stepZ() * distance;
      int surfaceHalves = startSurfaceHalves + plan.surfaceHalfHeight(column);
      PieceKind piece = plan.piece(column);
      String block;
      int y;
      if (piece == PieceKind.BOTTOM_SLAB) {
        y = Math.floorDiv(surfaceHalves - 1, 2);
        block = "minecraft:" + wood + "_slab[type=bottom]";
      } else {
        y = surfaceHalves / 2 - 1;
        block =
            piece == PieceKind.FULL_BLOCK
                ? "minecraft:" + wood + "_planks"
                : "minecraft:" + wood + "_slab[type=top]";
      }
      commands.add(
          "fill "
              + (x - acrossX)
              + " "
              + y
              + " "
              + (z - acrossZ)
              + " "
              + (x + acrossX)
              + " "
              + y
              + " "
              + (z + acrossZ)
              + " "
              + block);
    }
    return commands;
  }
}
