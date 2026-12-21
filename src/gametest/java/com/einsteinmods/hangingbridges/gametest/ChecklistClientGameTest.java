package com.einsteinmods.hangingbridges.gametest;

import static com.einsteinmods.hangingbridges.gametest.BridgeWalkthroughClientGameTest.button;
import static com.einsteinmods.hangingbridges.gametest.BridgeWalkthroughClientGameTest.center;
import static com.einsteinmods.hangingbridges.gametest.BridgeWalkthroughClientGameTest.clickAt;
import static com.einsteinmods.hangingbridges.gametest.BridgeWalkthroughClientGameTest.clickButton;
import static com.einsteinmods.hangingbridges.gametest.BridgeWalkthroughClientGameTest.ctrlScroll;
import static com.einsteinmods.hangingbridges.gametest.BridgeWalkthroughClientGameTest.expect;
import static com.einsteinmods.hangingbridges.gametest.BridgeWalkthroughClientGameTest.expectWalkable;
import static com.einsteinmods.hangingbridges.gametest.BridgeWalkthroughClientGameTest.rightClick;
import static com.einsteinmods.hangingbridges.gametest.BridgeWalkthroughClientGameTest.shape;
import static com.einsteinmods.hangingbridges.gametest.BridgeWalkthroughClientGameTest.widget;

import com.einsteinmods.hangingbridges.client.BridgeBlocks;
import com.einsteinmods.hangingbridges.client.BridgeTool;
import com.einsteinmods.hangingbridges.client.HangingBridgesClient;
import com.einsteinmods.hangingbridges.core.BridgeType;
import com.einsteinmods.hangingbridges.core.DeckPlan;
import com.einsteinmods.hangingbridges.core.DeckShape;
import com.einsteinmods.hangingbridges.core.PlanSession;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Arrays;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/**
 * The parts of the hand-test checklist the walkthrough does not cover, with real inputs and a
 * screenshot per step for a human to judge: the mode label through the whole Ctrl + scroll cycle,
 * the plain wheel still changing slot, every wrong-end message (no start, too short, too long, too
 * steep), a diagonal bridge built from its blocks and joined by sides end to end, the humpback
 * chosen with the panel's Type button and reshaped with its arrows, the arch next, Esc and Done
 * closing the panel, the block kept when the panel opens again, and the type kept for the next
 * bridge. Leaves the shared session and tool as it found them (hanging, oak, off).
 */
public final class ChecklistClientGameTest implements FabricClientGameTest {
  private static final int SCREENSHOT_WIDTH = 1280;
  private static final int SCREENSHOT_HEIGHT = 720;
  private static final int SETTLE_TICKS = 15;
  private static final int GROUND_Y = -61;

  /** Two pillars 20 blocks apart along X, the far one three blocks higher. */
  private static final int LOW_X = 0;

  private static final int LOW_TOP = -58;
  private static final int HIGH_X = 20;
  private static final int HIGH_TOP = -55;

  /** Six blocks above the low pillar, ten blocks away along Z: too steep to walk. */
  private static final int STEEP_Z = 10;

  private static final int STEEP_TOP = -52;

  /** A pillar 14 blocks along X and 9 along Z from the low one, a block higher: a diagonal. */
  private static final int DIAGONAL_X = 14;

  private static final int DIAGONAL_TOP = -57;
  private static final int DIAGONAL_Z = 9;

  /** Above the diagonal bridge, looking down at it. */
  private static final String DIAGONAL_VIEW = "tp @p 7 -44 -6 0 55";

  /** Past the longest bridge from the low pillar. */
  private static final int TOO_FAR_X = 130;

  /** Off, mark start, mark end, modify. */
  private static final int MODE_COUNT = 4;

  private static final int RESHAPE_PRESSES = 2;
  private static final String MATERIAL_QUERY = "spruce";
  private static final String MATERIAL_SLAB_ID = "minecraft:spruce_slab";
  private static final int FIRST_ROW_OFFSET = 10;

  /** Looking south at the pillars from beside them (yaw 0 looks toward +Z). */
  private static final String SIDE_VIEW = "tp @p 10 -54 -18 0 14";

  @Override
  public void runTest(ClientGameTestContext context) {
    if (DemoGifsClientGameTest.recording()) {
      return;
    }
    context.getInput().resizeWindow(SCREENSHOT_WIDTH, SCREENSHOT_HEIGHT);
    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      world.getConnection().waitForChunksRender();
      TestServerContext server = world.getServer();
      buildPillars(server);
      server.runOnServer(
          minecraftServer -> {
            ServerPlayer player = minecraftServer.getPlayerList().getPlayers().getFirst();
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.getInventory().setItem(0, new ItemStack(Items.WOODEN_SHOVEL));
            player.getInventory().setSelectedSlot(0);
          });

      modesAndWheel(context, server, world);
      wrongEnds(context, server, world);
      diagonalBridge(context, server, world);
      humpbackFromThePanel(context, server, world);
      typeKeptForTheNextBridge(context, server, world);

      // Back to off, hanging and oak: the session and the tool outlive this test.
      ctrlScroll(context, -1);
      ctrlScroll(context, -1);
      expectToolOff(context, "two more steps from mark end come back to off");
      context.runOnClient(
          minecraft -> {
            PlanSession session = HangingBridgesClient.session();
            session.setType(BridgeType.HANGING);
            session.setMaterial(PlanSession.DEFAULT_MATERIAL_SLAB_ID, true);
            session.clear();
          });
    }
  }

  /** Off → mark start → mark end, the label for each; the plain wheel still changes slot. */
  private static void modesAndWheel(
      ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world) {
    look(context, server, world, SIDE_VIEW);
    // The mode outlives worlds and the walkthrough leaves it on: step round to off.
    for (int step = 0; step < MODE_COUNT && toolOn(context); step++) {
      ctrlScroll(context, -1);
    }
    expectToolOff(context, "Ctrl + scroll reaches off");
    context.takeScreenshot("check-01-off-no-label");
    ctrlScroll(context, -1);
    context.waitTicks(SETTLE_TICKS);
    context.takeScreenshot("check-02-mode-mark-start");

    context.getInput().scroll(-1);
    context.waitTick();
    expectSlot(context, 1, "the wheel without Ctrl moves to the next slot");
    context.getInput().scroll(1);
    context.waitTick();
    expectSlot(context, 0, "the wheel without Ctrl moves back");

    ctrlScroll(context, -1);
    context.waitTicks(SETTLE_TICKS);
    context.takeScreenshot("check-03-mode-mark-end");
  }

  /** Each wrong end shows its message and leaves the plan unmade. Starts in mark end mode. */
  private static void wrongEnds(
      ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world) {
    clickBlockBelow(context, server, world, 5, GROUND_Y, 0);
    context.takeScreenshot("check-04-error-no-start");
    expect(context, "an end without a start marks nothing", session -> !session.hasStart());

    ctrlScroll(context, 1);
    clickBlockBelow(context, server, world, LOW_X, LOW_TOP, 0);
    expect(context, "start marked on the low pillar", session -> session.hasStart());
    ctrlScroll(context, -1);

    wrongEnd(context, server, world, LOW_X + 1, GROUND_Y, 0, "check-06-error-too-short");
    wrongEnd(context, server, world, TOO_FAR_X, GROUND_Y, 0, "check-07-error-too-long");
    wrongEnd(context, server, world, LOW_X, STEEP_TOP, STEEP_Z, "check-08-error-too-steep");
  }

  private static void wrongEnd(
      ClientGameTestContext context,
      TestServerContext server,
      TestSingleplayerContext world,
      int x,
      int y,
      int z,
      String screenshot) {
    clickBlockBelow(context, server, world, x, y, z);
    context.takeScreenshot(screenshot);
    expect(
        context,
        screenshot + ": the start stays and no plan is made",
        session -> session.hasStart() && session.startX() == LOW_X && session.plan() == null);
  }

  /**
   * A diagonal end plans a deck whose blocks, built, step one block along the longer axis per
   * column and share a side with the next column, from the start pillar to the end pillar. Starts
   * and ends in mark end mode, start on the low pillar.
   */
  private static void diagonalBridge(
      ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world) {
    clickBlockBelow(context, server, world, DIAGONAL_X, DIAGONAL_TOP, DIAGONAL_Z);
    BridgeBlocks blocks =
        context.computeOnClient(
            minecraft -> {
              PlanSession session = HangingBridgesClient.session();
              DeckPlan plan = session.plan();
              if (plan == null || plan.jumpCount() != 0 || plan.span() != DIAGONAL_X) {
                throw new AssertionError("the diagonal end should plan a walkable deck: " + plan);
              }
              BridgeBlocks built = BridgeBlocks.of(session, plan);
              expectJoinedBySides(session, plan, built);
              return built;
            });
    server.runOnServer(
        minecraftServer -> {
          for (BridgeBlocks.PlacedBlock placed : blocks.blocks()) {
            minecraftServer.overworld().setBlockAndUpdate(placed.pos(), placed.state());
          }
        });
    look(context, server, world, DIAGONAL_VIEW);
    context.takeScreenshot("check-05-diagonal-built");
    server.runOnServer(
        minecraftServer -> {
          for (BridgeBlocks.PlacedBlock placed : blocks.blocks()) {
            minecraftServer
                .overworld()
                .setBlockAndUpdate(placed.pos(), Blocks.AIR.defaultBlockState());
          }
        });
  }

  /**
   * Every built column sits one block further along the longer axis than the one before and shares
   * a row with it; the first shares the start's row, the last the end's.
   */
  private static void expectJoinedBySides(PlanSession session, DeckPlan plan, BridgeBlocks blocks) {
    int columns = plan.columnCount();
    int[] firstRow = new int[columns + 2];
    int[] lastRow = new int[columns + 2];
    Arrays.fill(firstRow, Integer.MAX_VALUE);
    Arrays.fill(lastRow, Integer.MIN_VALUE);
    firstRow[0] = 0;
    lastRow[0] = 0;
    int endRow = session.sideShift(plan.span());
    firstRow[columns + 1] = endRow;
    lastRow[columns + 1] = endRow;
    for (BridgeBlocks.PlacedBlock placed : blocks.blocks()) {
      int dx = placed.pos().getX() - session.startX();
      int dz = placed.pos().getZ() - session.startZ();
      int along = dx * session.stepX() + dz * session.stepZ();
      int row = -dx * session.stepZ() + dz * session.stepX();
      if (along < 1 || along > columns) {
        throw new AssertionError("a deck block outside the columns: " + placed.pos());
      }
      firstRow[along] = Math.min(firstRow[along], row);
      lastRow[along] = Math.max(lastRow[along], row);
    }
    for (int along = 1; along <= columns + 1; along++) {
      if (lastRow[along] - firstRow[along] + 1 <= 0
          || firstRow[along] > lastRow[along - 1]
          || lastRow[along] < firstRow[along - 1]) {
        throw new AssertionError("column " + along + " does not touch the one before: " + plan);
      }
    }
  }

  /** Type button, arrows and keys on a humpback; Esc and Done close; the block is kept. */
  private static void humpbackFromThePanel(
      ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world) {
    clickBlockBelow(context, server, world, HIGH_X, HIGH_TOP, 0);
    expect(context, "the far pillar plans a hanging deck", session -> session.plan() != null);
    ctrlScroll(context, -1);
    look(context, server, world, SIDE_VIEW);
    context.takeScreenshot("check-09-mode-modify-hanging");

    rightClick(context);
    expectEditing(context, true, "right-click in modify mode opens the panel");
    clickButton(context, "Type: Hanging");
    expect(
        context,
        "the Type button switches to a walkable humpback",
        session ->
            session.type() == BridgeType.HUMPBACK
                && session.plan() != null
                && session.plan().type() == BridgeType.HUMPBACK
                && session.plan().jumpCount() == 0);
    context.runOnClient(minecraft -> button(minecraft, "Type: Humpback"));
    context.waitTicks(SETTLE_TICKS);
    context.takeScreenshot("check-10-humpback");

    DeckShape initial = shape(context);
    for (int click = 0; click < RESHAPE_PRESSES; click++) {
      clickButton(context, "↓");
    }
    DeckShape lower = shape(context);
    if (lower.depthHalfBlocks() >= initial.depthHalfBlocks()) {
      throw new AssertionError("↓ should lower the peak: " + initial + " " + lower);
    }
    expectWalkable(context);
    context.waitTicks(SETTLE_TICKS);
    context.takeScreenshot("check-11-humpback-lower");

    for (int press = 0; press < 2 * RESHAPE_PRESSES; press++) {
      context.getInput().pressKey(InputConstants.KEY_UP);
    }
    DeckShape higher = shape(context);
    if (higher.depthHalfBlocks() <= lower.depthHalfBlocks()) {
      throw new AssertionError("the ↑ key should raise the peak: " + lower + " " + higher);
    }
    expectWalkable(context);
    context.waitTicks(SETTLE_TICKS);
    context.takeScreenshot("check-12-humpback-higher");

    for (int press = 0; press < RESHAPE_PRESSES; press++) {
      clickButton(context, "←");
    }
    DeckShape moved = shape(context);
    if (moved.bottomColumn() == higher.bottomColumn()) {
      throw new AssertionError("← should move the peak: " + higher + " " + moved);
    }
    expectWalkable(context);
    context.waitTicks(SETTLE_TICKS);
    context.takeScreenshot("check-13-humpback-moved");

    clickButton(context, "Type: Humpback");
    expect(
        context,
        "the Type button switches to a walkable arch",
        session ->
            session.type() == BridgeType.ARCH
                && session.plan() != null
                && session.plan().hasArch()
                && session.plan().jumpCount() == 0);
    context.waitTicks(SETTLE_TICKS);
    context.takeScreenshot("check-14-arch");

    DeckShape arch = shape(context);
    for (int click = 0; click < RESHAPE_PRESSES; click++) {
      clickButton(context, "↓");
    }
    DeckShape deeper = shape(context);
    if (deeper.depthHalfBlocks() <= arch.depthHalfBlocks()) {
      throw new AssertionError("↓ should lower the arch's feet: " + arch + " " + deeper);
    }
    expectWalkable(context);
    context.waitTicks(SETTLE_TICKS);
    context.takeScreenshot("check-15-arch-deeper");

    clickButton(context, "Type: Arch");
    expect(
        context,
        "the Type button switches back to hanging",
        session -> session.type() == BridgeType.HANGING);
    context.waitTicks(SETTLE_TICKS);
    context.takeScreenshot("check-16-back-to-hanging");
    clickButton(context, "Type: Hanging");
    expect(context, "back to the humpback", session -> session.type() == BridgeType.HUMPBACK);

    context.getInput().pressKey(InputConstants.KEY_ESCAPE);
    context.waitTick();
    expectEditing(context, false, "Esc closes the panel");

    rightClick(context);
    expectEditing(context, true, "the panel opens again");
    clickAt(context, minecraft -> center(widget(minecraft, EditBox.class)));
    context.getInput().typeChars(MATERIAL_QUERY);
    context.waitTick();
    clickAt(
        context,
        minecraft -> {
          AbstractSelectionList<?> list = widget(minecraft, AbstractSelectionList.class);
          return new int[] {list.getRowLeft() + FIRST_ROW_OFFSET, list.getY() + FIRST_ROW_OFFSET};
        });
    clickButton(context, "Done");
    expectEditing(context, false, "Done closes the panel");
    expect(context, "spruce picked", session -> session.materialSlabId().equals(MATERIAL_SLAB_ID));

    look(context, server, world, SIDE_VIEW);
    rightClick(context);
    expectEditing(context, true, "the panel opens a third time");
    context.waitTicks(SETTLE_TICKS);
    context.takeScreenshot("check-17-reopened-spruce-kept");
    expect(
        context,
        "spruce still chosen after reopening",
        session -> session.materialSlabId().equals(MATERIAL_SLAB_ID));
    context.getInput().pressKey(InputConstants.KEY_ESCAPE);
    context.waitTick();
  }

  /** Off, then a new bridge marked the other way round: still a humpback. */
  private static void typeKeptForTheNextBridge(
      ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world) {
    ctrlScroll(context, -1);
    expectToolOff(context, "one step after modify comes back to off");
    look(context, server, world, SIDE_VIEW);
    context.takeScreenshot("check-18-off-again-no-label");

    ctrlScroll(context, -1);
    clickBlockBelow(context, server, world, HIGH_X, HIGH_TOP, 0);
    ctrlScroll(context, -1);
    clickBlockBelow(context, server, world, LOW_X, LOW_TOP, 0);
    expect(
        context,
        "the next bridge keeps the humpback",
        session -> session.plan() != null && session.plan().type() == BridgeType.HUMPBACK);
    look(context, server, world, SIDE_VIEW);
    context.takeScreenshot("check-19-next-bridge-humpback");
  }

  /** Stone pillars on a flat world, at noon. */
  private static void buildPillars(TestServerContext server) {
    server.runCommand("time set noon");
    pillar(server, LOW_X, LOW_TOP, 0);
    pillar(server, HIGH_X, HIGH_TOP, 0);
    pillar(server, LOW_X, STEEP_TOP, STEEP_Z);
    pillar(server, DIAGONAL_X, DIAGONAL_TOP, DIAGONAL_Z);
  }

  private static void pillar(TestServerContext server, int x, int top, int z) {
    server.runCommand(
        "fill " + x + " " + GROUND_Y + " " + z + " " + x + " " + top + " " + z + " stone");
  }

  /** Stands on the block and looks straight down at it, then right-clicks. */
  private static void clickBlockBelow(
      ClientGameTestContext context,
      TestServerContext server,
      TestSingleplayerContext world,
      int x,
      int y,
      int z) {
    look(context, server, world, "tp @p " + (x + 0.5) + " " + (y + 1) + " " + (z + 0.5) + " 0 90");
    rightClick(context);
  }

  private static void look(
      ClientGameTestContext context,
      TestServerContext server,
      TestSingleplayerContext world,
      String teleport) {
    server.runCommand(teleport);
    context.waitTicks(SETTLE_TICKS);
    world.getConnection().waitForChunksRender();
  }

  private static boolean toolOn(ClientGameTestContext context) {
    return context.computeOnClient(minecraft -> HangingBridgesClient.tool().blocksUse(minecraft));
  }

  private static void expectToolOff(ClientGameTestContext context, String what) {
    context.runOnClient(
        minecraft -> {
          if (HangingBridgesClient.tool().blocksUse(minecraft)) {
            throw new AssertionError("expected: " + what);
          }
        });
  }

  private static void expectEditing(ClientGameTestContext context, boolean editing, String what) {
    context.runOnClient(
        minecraft -> {
          if (BridgeTool.isEditing(minecraft) != editing) {
            throw new AssertionError("expected: " + what);
          }
        });
  }

  private static void expectSlot(ClientGameTestContext context, int slot, String what) {
    context.runOnClient(
        minecraft -> {
          if (minecraft.player == null
              || minecraft.player.getInventory().getSelectedSlot() != slot) {
            throw new AssertionError("expected: " + what);
          }
        });
  }
}
