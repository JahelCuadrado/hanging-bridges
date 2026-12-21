package com.einsteinmods.hangingbridges.gametest;

import com.einsteinmods.hangingbridges.client.HangingBridgesClient;
import com.einsteinmods.hangingbridges.core.EndsCheck;
import com.einsteinmods.hangingbridges.core.PlanSession;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Dev-only showcase image for the mod page: a rope bridge half built in spruce across a river gorge
 * whose cliffs differ in height, the rest still shown as the ghost plan, HUD hidden. Saved as
 * {@code build/run/clientGameTest/screenshots/*_showcase.png} at 1920x1080.
 */
public final class ShowcaseImageClientGameTest implements FabricClientGameTest {
  private static final int IMAGE_WIDTH = 1920;
  private static final int IMAGE_HEIGHT = 1080;
  private static final int SHOWCASE_RENDER_DISTANCE = 8;
  private static final int LOW_CLIFF_TOP = -46;
  private static final int HIGH_CLIFF_TOP = -43;
  private static final int FAR_CLIFF_X = 24;
  private static final int BUILT_COLUMNS = 14;
  private static final int DECK_HALF_WIDTH = 1;
  private static final int EXTRA_DEPTH_HALF_BLOCKS = 2;
  private static final int SETTLE_TICKS = 100;

  /** The gorge runs this far either side of the bridge, past the visible distance. */
  private static final int GORGE_REACH = 60;

  /** Slices along the gorge small enough for one {@code fill} (32768 blocks). */
  private static final int FILL_SLICE = 30;

  @Override
  public void runTest(ClientGameTestContext context) {
    if (DemoGifsClientGameTest.recording()) {
      return;
    }
    context.getInput().resizeWindow(IMAGE_WIDTH, IMAGE_HEIGHT);
    // Before the world exists, so the integrated server sends that far too.
    context.runOnClient(
        minecraft -> minecraft.options.renderDistance().set(SHOWCASE_RENDER_DISTANCE));
    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      TestServerContext server = world.getServer();
      buildGorge(server);
      context.runOnClient(
          minecraft -> {
            PlanSession session = HangingBridgesClient.session();
            session.markStart(0, LOW_CLIFF_TOP, 0);
            if (session.markEnd(FAR_CLIFF_X, HIGH_CLIFF_TOP, 0) != EndsCheck.VALID) {
              throw new AssertionError("showcase ends should plan a bridge");
            }
            session.adjustDepth(EXTRA_DEPTH_HALF_BLOCKS);
          });
      List<String> deck =
          context.computeOnClient(
              minecraft -> DeckCommands.build("spruce", BUILT_COLUMNS, DECK_HALF_WIDTH));
      for (String command : deck) {
        server.runCommand(command);
      }
      server.runCommand("tp @p 12 -39 -19 0 14");
      server.runOnServer(
          minecraftServer -> {
            var player = minecraftServer.getPlayerList().getPlayers().getFirst();
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
          });
      context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
      // waitForChunksRender never settles at this render distance: give the chunks fixed time.
      context.waitTicks(SETTLE_TICKS);
      context.takeScreenshot("showcase");
      context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
      context.runOnClient(minecraft -> HangingBridgesClient.session().clear());
    }
  }

  /** Two grassy stone cliffs, the far one three blocks higher, a river below, a few trees. */
  private static void buildGorge(TestServerContext server) {
    server.runCommand("gamemode creative @p");
    server.runCommand("time set 6000");
    server.runCommand("weather clear");
    cliff(server, -40, 0, LOW_CLIFF_TOP);
    cliff(server, FAR_CLIFF_X, FAR_CLIFF_X + 40, HIGH_CLIFF_TOP);
    server.runCommand(
        "fill 1 -61 "
            + -GORGE_REACH
            + " "
            + (FAR_CLIFF_X - 1)
            + " -61 "
            + GORGE_REACH
            + " minecraft:water");
    // Posts with lanterns at both ends of the deck.
    post(server, 0, LOW_CLIFF_TOP);
    post(server, FAR_CLIFF_X, HIGH_CLIFF_TOP);
    server.runCommand("place feature minecraft:oak -8 " + (LOW_CLIFF_TOP + 1) + " -6");
    server.runCommand("place feature minecraft:birch -5 " + (LOW_CLIFF_TOP + 1) + " 8");
    server.runCommand("place feature minecraft:oak 32 " + (HIGH_CLIFF_TOP + 1) + " -5");
    server.runCommand("place feature minecraft:birch 30 " + (HIGH_CLIFF_TOP + 1) + " 9");
    server.runCommand("place feature minecraft:oak -6 " + (LOW_CLIFF_TOP + 1) + " 26");
    server.runCommand("place feature minecraft:oak 29 " + (HIGH_CLIFF_TOP + 1) + " 30");
  }

  /** A grassy stone cliff along the gorge, filled in slices under vanilla's fill limit. */
  private static void cliff(TestServerContext server, int fromX, int toX, int top) {
    for (int z = -GORGE_REACH; z <= GORGE_REACH; z += FILL_SLICE) {
      String from = " " + z + " ";
      String to = " " + Math.min(z + FILL_SLICE - 1, GORGE_REACH) + " ";
      server.runCommand(
          "fill " + fromX + " -60" + from + toX + " " + (top - 3) + to + "minecraft:stone");
      server.runCommand(
          "fill " + fromX + " " + (top - 2) + from + toX + " " + (top - 1) + to + "minecraft:dirt");
      server.runCommand(
          "fill " + fromX + " " + top + from + toX + " " + top + to + "minecraft:grass_block");
    }
  }

  private static void post(TestServerContext server, int x, int top) {
    for (int z = -2; z <= 2; z += 4) {
      server.runCommand(
          "fill "
              + x
              + " "
              + (top + 1)
              + " "
              + z
              + " "
              + x
              + " "
              + (top + 2)
              + " "
              + z
              + " minecraft:spruce_log");
      server.runCommand("setblock " + x + " " + (top + 3) + " " + z + " minecraft:lantern");
    }
  }
}
