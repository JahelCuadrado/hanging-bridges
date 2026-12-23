package com.einsteinmods.hangingbridges.gametest;

import com.einsteinmods.hangingbridges.client.DeckMaterials;
import com.einsteinmods.hangingbridges.client.HangingBridgesClient;
import com.einsteinmods.hangingbridges.client.PlanRendererTiming;
import com.einsteinmods.hangingbridges.core.BridgeType;
import com.einsteinmods.hangingbridges.core.DeckPlan;
import com.einsteinmods.hangingbridges.core.EndsCheck;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Marks a bridge between two stone pillars of different heights in a flat world, takes a screenshot
 * of the ghost plan ({@code build/run/clientGameTest/screenshots}) for a human to judge, then
 * checks that clearing the plan and leaving the world leave nothing to draw. Before the world, it
 * times the drawing of the largest plan, narrow and wide, and checks the material list against the
 * game's slabs.
 */
public final class GhostPlanClientGameTest implements FabricClientGameTest {
  private static final int GROUND_Y = -61;
  private static final int LOW_END_Y = -58;
  private static final int HIGH_END_Y = -55;
  private static final int SPAN = 20;
  private static final int RENDER_TICKS = 10;

  /** The largest plan must draw without allocating. */
  private static final double MAX_BYTES_PER_FRAME = 1.0;

  /** A wide deck, to show the drawing does not grow with the width. */
  private static final int WIDE_DECK = 64;

  /** 26.4 slabs that pair with a full block: all 106 but the petrified oak one. */
  private static final int VANILLA_MATERIALS = 105;

  private static final List<String> VANILLA_UNPAIRED = List.of("minecraft:petrified_oak_slab");

  /** Slabs whose block is not their name without "_slab", one per pattern. */
  private static final Map<String, String> TRICKY_PAIRS =
      Map.of(
          "minecraft:bamboo_slab", "minecraft:bamboo_planks",
          "minecraft:brick_slab", "minecraft:bricks",
          "minecraft:nether_brick_slab", "minecraft:nether_bricks",
          "minecraft:quartz_slab", "minecraft:quartz_block",
          "minecraft:deepslate_tile_slab", "minecraft:deepslate_tiles",
          "minecraft:white_wool_slab", "minecraft:white_wool",
          "minecraft:waxed_oxidized_cut_copper_slab", "minecraft:waxed_oxidized_cut_copper");

  private static final Logger LOGGER = LoggerFactory.getLogger("hangingbridges-gametest");

  private static PlanRendererTiming.Result timeLargestPlan(int deckWidth, BridgeType type) {
    PlanRendererTiming.Result timing = PlanRendererTiming.measureLargestPlan(deckWidth, type);
    LOGGER.info(
        "PlanRenderer#render, largest plan, {}, width {}: {} ns/frame, {} B/frame, {} vertices/frame",
        type,
        deckWidth,
        String.format(Locale.ROOT, "%.0f", timing.nanosPerFrame()),
        String.format(Locale.ROOT, "%.2f", timing.bytesPerFrame()),
        timing.verticesPerFrame());
    if (timing.bytesPerFrame() > MAX_BYTES_PER_FRAME) {
      throw new AssertionError("drawing allocates " + timing.bytesPerFrame() + " B per frame");
    }
    return timing;
  }

  /** Every vanilla slab but the petrified oak one is offered, each paired with its block. */
  private static void checkMaterials(ClientGameTestContext context) {
    context.runOnClient(
        minecraft -> {
          List<String> unpaired = DeckMaterials.unpairedSlabIds();
          if (!unpaired.equals(VANILLA_UNPAIRED)) {
            throw new AssertionError("slabs without a full block: " + unpaired);
          }
          Map<String, String> pairs = DeckMaterials.fullBlockIdsBySlabId();
          if (pairs.size() != VANILLA_MATERIALS) {
            throw new AssertionError("materials offered: " + pairs.size());
          }
          for (Map.Entry<String, String> tricky : TRICKY_PAIRS.entrySet()) {
            if (!tricky.getValue().equals(pairs.get(tricky.getKey()))) {
              throw new AssertionError(
                  tricky.getKey() + " pairs with " + pairs.get(tricky.getKey()));
            }
          }
        });
  }

  @Override
  public void runTest(ClientGameTestContext context) {
    if (DemoGifsClientGameTest.recording()) {
      return;
    }
    PlanRendererTiming.Result narrow = timeLargestPlan(1, BridgeType.HANGING);
    PlanRendererTiming.Result wide = timeLargestPlan(WIDE_DECK, BridgeType.HANGING);
    timeLargestPlan(1, BridgeType.ARCH);
    if (wide.verticesPerFrame() != narrow.verticesPerFrame()) {
      throw new AssertionError(
          "a wide deck should draw as many lines as a narrow one: "
              + narrow.verticesPerFrame()
              + " vs "
              + wide.verticesPerFrame());
    }
    checkMaterials(context);

    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      world.getConnection().waitForChunksRender();
      TestServerContext server = world.getServer();
      server.runCommand("fill 0 " + GROUND_Y + " 0 0 " + LOW_END_Y + " 0 minecraft:stone");
      server.runCommand(
          "fill " + SPAN + " " + GROUND_Y + " 0 " + SPAN + " " + HIGH_END_Y + " 0 minecraft:stone");
      server.runCommand("tp @p " + SPAN / 2 + " -56 -16 0 10");
      server.runCommand("time set noon");
      context.waitTicks(RENDER_TICKS);

      context.runOnClient(
          minecraft -> {
            expect(EndsCheck.VALID, HangingBridgesClient.session().markStart(0, LOW_END_Y, 0));
            expect(EndsCheck.VALID, HangingBridgesClient.session().markEnd(SPAN, HIGH_END_Y, 0));
            if (HangingBridgesClient.session().plan() == null) {
              throw new AssertionError("second end should plan the deck");
            }
          });
      world.getConnection().waitForChunksRender();
      context.waitTicks(RENDER_TICKS);
      context.takeScreenshot("hanging-bridges-ghost-plan");

      context.runOnClient(minecraft -> HangingBridgesClient.session().adjustDepth(4));
      context.waitTicks(RENDER_TICKS);
      context.takeScreenshot("hanging-bridges-ghost-plan-deeper");

      context.runOnClient(
          minecraft -> {
            HangingBridgesClient.session().setType(BridgeType.HUMPBACK);
            DeckPlan humpback = HangingBridgesClient.session().plan();
            if (humpback == null
                || humpback.type() != BridgeType.HUMPBACK
                || humpback.jumpCount() != 0) {
              throw new AssertionError("switching type should plan a walkable humpback");
            }
          });
      context.waitTicks(RENDER_TICKS);
      context.takeScreenshot("hanging-bridges-ghost-plan-humpback");

      context.runOnClient(
          minecraft -> {
            HangingBridgesClient.session().setType(BridgeType.ARCH);
            DeckPlan arch = HangingBridgesClient.session().plan();
            if (arch == null || !arch.hasArch() || arch.jumpCount() != 0) {
              throw new AssertionError("switching type should plan a walkable arch");
            }
          });
      context.waitTicks(RENDER_TICKS);
      context.takeScreenshot("hanging-bridges-ghost-plan-arch");

      // With "Improved Transparency" vanilla throws on a line type without OIT pipelines.
      context.runOnClient(minecraft -> minecraft.options.improvedTransparency().set(true));
      context.waitTicks(RENDER_TICKS);
      context.takeScreenshot("hanging-bridges-ghost-plan-improved-transparency");
      context.runOnClient(minecraft -> minecraft.options.improvedTransparency().set(false));
      // The session outlives this test: leave the default type for the others.
      context.runOnClient(minecraft -> HangingBridgesClient.session().setType(BridgeType.HANGING));

      context.runOnClient(
          minecraft -> {
            HangingBridgesClient.session().clear();
            if (HangingBridgesClient.session().hasStart()) {
              throw new AssertionError("clear should forget the ends");
            }
            HangingBridgesClient.session().markStart(0, LOW_END_Y, 0);
          });
    }
    context.runOnClient(
        minecraft -> {
          if (HangingBridgesClient.session().hasStart()) {
            throw new AssertionError("leaving the world should forget the plan");
          }
        });
  }

  private static void expect(EndsCheck expected, EndsCheck actual) {
    if (expected != actual) {
      throw new AssertionError("expected " + expected + " but was " + actual);
    }
  }
}
