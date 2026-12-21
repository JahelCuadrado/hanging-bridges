package com.einsteinmods.hangingbridges.gametest;

import com.einsteinmods.hangingbridges.client.BridgeBlocks;
import com.einsteinmods.hangingbridges.client.BridgeTool;
import com.einsteinmods.hangingbridges.client.HangingBridgesClient;
import com.einsteinmods.hangingbridges.core.DeckPlan;
import com.einsteinmods.hangingbridges.core.DeckShape;
import com.einsteinmods.hangingbridges.core.PlanSession;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;

/**
 * The whole player flow with the wooden shovel and the real inputs (right-click, Ctrl + scroll,
 * mouse clicks on the edit panel, arrow keys, typing), with a screenshot at each step for a human
 * to judge: mark both banks of a river whose banks differ in height, open the edit panel, reshape
 * the deck with its buttons and the arrow keys, widen it, pick spruce from the searchable list,
 * close the panel with a right-click, build the deck it describes and clear the plan. Checks that
 * the shovel starts off (a plain shovel that makes paths), that once on it never turns the marked
 * grass into a path, that the panel does not pause the game and that each input changes the plan as
 * expected. Screenshots land in {@code build/run/clientGameTest/screenshots}.
 */
public final class BridgeWalkthroughClientGameTest implements FabricClientGameTest {
  private static final int SCREENSHOT_WIDTH = 1280;
  private static final int SCREENSHOT_HEIGHT = 720;
  private static final int LOW_BANK_TOP = -58;
  private static final int HIGH_BANK_TOP = -55;
  private static final int FAR_BANK_X = 20;
  private static final int SETTLE_TICKS = 15;

  /** More ↓ clicks than this bridge can take before it would need a jump. */
  private static final int DEPTH_PRESSES = 16;

  private static final int BOTTOM_PRESSES = 2;
  private static final int WIDER_CLICKS = 2;
  private static final String MATERIAL_QUERY = "spruce";
  private static final String MATERIAL_SLAB_ID = "minecraft:spruce_slab";

  /** GUI pixels into the material list's first row, below its top edge. */
  private static final int FIRST_ROW_OFFSET = 10;

  /** Looking south at the whole bridge from beside it. */
  private static final String MODIFY_VIEW = "tp @p 10 -52 -17 0 22";

  private static final BlockPos START = new BlockPos(0, LOW_BANK_TOP, 0);

  @Override
  public void runTest(ClientGameTestContext context) {
    if (DemoGifsClientGameTest.recording()) {
      return;
    }
    context.getInput().resizeWindow(SCREENSHOT_WIDTH, SCREENSHOT_HEIGHT);
    KeyMapping clear = bind(context, "key.hangingbridges.clear", InputConstants.KEY_K);

    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      world.getConnection().waitForChunksRender();
      TestServerContext server = world.getServer();
      buildRiverBanks(server);
      // Creative and flying, so the camera stays where each step puts it; the shovel in hand.
      server.runOnServer(
          minecraftServer -> {
            ServerPlayer player = minecraftServer.getPlayerList().getPlayers().getFirst();
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.getInventory().setItem(0, new ItemStack(Items.WOODEN_SHOVEL));
            player.getInventory().setSelectedSlot(0);
          });

      // Aim at the top of the low bank's edge block (yaw/pitch: "tp facing" aims from the feet).
      server.runCommand("tp @p -2.5 -57 0.5 -90 26");
      context.waitTicks(SETTLE_TICKS);
      context.takeScreenshot("tool-1-shovel-in-hand");
      // Off by default: a plain shovel that makes a path and marks nothing.
      rightClick(context);
      server.runOnServer(
          minecraftServer -> {
            if (!minecraftServer.overworld().getBlockState(START).is(Blocks.DIRT_PATH)) {
              throw new AssertionError("the shovel should start off and make a path");
            }
          });
      expect(context, "the shovel starts off and marks nothing", session -> !session.hasStart());
      server.runCommand(
          "setblock " + START.getX() + " " + START.getY() + " " + START.getZ() + " grass_block");
      ctrlScroll(context, -1);
      rightClick(context);
      context.takeScreenshot("tool-2-start-marked");
      server.runOnServer(
          minecraftServer -> {
            if (!minecraftServer.overworld().getBlockState(START).is(Blocks.GRASS_BLOCK)) {
              throw new AssertionError("the shovel turned the marked grass into a path");
            }
          });
      expect(
          context,
          "start marked at the bank edge",
          session ->
              session.hasStart()
                  && session.startX() == START.getX()
                  && session.startY() == START.getY());

      ctrlScroll(context, -1);
      server.runCommand("tp @p 23.5 -54 0.5 90 31");
      context.waitTicks(SETTLE_TICKS);
      rightClick(context);
      expect(context, "marking the far bank plans the deck", session -> session.plan() != null);

      ctrlScroll(context, -1);
      server.runCommand(MODIFY_VIEW);
      context.waitTicks(SETTLE_TICKS);
      world.getConnection().waitForChunksRender();
      context.takeScreenshot("tool-3-plan-modify-mode");
      DeckShape initial = shape(context);

      rightClick(context);
      context.runOnClient(
          minecraft -> {
            if (!BridgeTool.isEditing(minecraft)) {
              throw new AssertionError("right-click in modify mode should open the edit panel");
            }
            if (minecraft.isPaused()) {
              throw new AssertionError("the edit panel must not pause the game");
            }
          });
      context.takeScreenshot("tool-4-edit-panel");
      for (int click = 0; click < DEPTH_PRESSES; click++) {
        clickButton(context, "↓");
      }
      context.waitTicks(SETTLE_TICKS);
      context.takeScreenshot("tool-5-hangs-lower");
      DeckShape deepest = shape(context);
      if (deepest.depthHalfBlocks() <= initial.depthHalfBlocks()
          || deepest.depthHalfBlocks() >= initial.depthHalfBlocks() + DEPTH_PRESSES) {
        throw new AssertionError(
            "the down button should deepen the bottom up to the walkable limit: "
                + initial
                + " "
                + deepest);
      }
      expectWalkable(context);
      buildStairsAndCheckTheirBacks(context, server);
      for (int click = initial.depthHalfBlocks(); click < deepest.depthHalfBlocks(); click++) {
        clickButton(context, "↑");
      }
      DeckShape raised = shape(context);
      if (!raised.equals(initial)) {
        throw new AssertionError(
            "the up button should raise the bottom: " + initial + " " + raised);
      }
      // The arrow keys press the panel's arrows. Looking south at a bridge running east from the
      // start: screen right is west, toward the start, so right moves the bottom toward the start.
      for (int press = 0; press < BOTTOM_PRESSES; press++) {
        context.getInput().pressKey(InputConstants.KEY_RIGHT);
      }
      context.waitTicks(SETTLE_TICKS);
      DeckShape moved = shape(context);
      if (moved.bottomColumn() != raised.bottomColumn() - BOTTOM_PRESSES) {
        throw new AssertionError(
            "the right arrow key should move the bottom right: " + raised + " " + moved);
      }

      for (int click = 0; click < WIDER_CLICKS; click++) {
        clickButton(context, "+");
      }
      expect(
          context,
          "two clicks on + make the deck three blocks wide",
          session -> session.width().blocks() == 1 + WIDER_CLICKS);
      clickAt(context, minecraft -> center(widget(minecraft, EditBox.class)));
      context.getInput().typeChars(MATERIAL_QUERY);
      context.waitTick();
      clickAt(
          context,
          minecraft -> {
            AbstractSelectionList<?> list = widget(minecraft, AbstractSelectionList.class);
            return new int[] {list.getRowLeft() + FIRST_ROW_OFFSET, list.getY() + FIRST_ROW_OFFSET};
          });
      expect(
          context,
          "searching and clicking the first row picks spruce",
          session -> session.materialSlabId().equals(MATERIAL_SLAB_ID));
      context.waitTicks(SETTLE_TICKS);
      context.takeScreenshot("tool-6-wide-spruce");

      // A right-click outside the panel closes it.
      clickAt(
          context,
          minecraft ->
              new int[] {
                minecraft.getWindow().getGuiScaledWidth() / 4,
                minecraft.getWindow().getGuiScaledHeight() / 2
              },
          InputConstants.MOUSE_BUTTON_RIGHT);
      context.runOnClient(
          minecraft -> {
            if (BridgeTool.isEditing(minecraft)) {
              throw new AssertionError("a right-click outside the panel should close it");
            }
          });
      List<BridgeBlocks.PlacedBlock> deck =
          context.computeOnClient(
              minecraft -> {
                PlanSession session = HangingBridgesClient.session();
                DeckPlan plan = session.plan();
                if (plan == null) {
                  throw new AssertionError("no plan to build");
                }
                return BridgeBlocks.of(session, plan).blocks();
              });
      if (deck.size() != (FAR_BANK_X - 1) * (1 + WIDER_CLICKS)) {
        throw new AssertionError(
            "a three-wide deck should have three pieces per column: " + deck.size());
      }
      server.runOnServer(
          minecraftServer -> {
            for (BridgeBlocks.PlacedBlock block : deck) {
              minecraftServer.overworld().setBlockAndUpdate(block.pos(), block.state());
            }
          });
      // The test's cursor moves turn the camera once the panel lets the mouse go: look again.
      server.runCommand(MODIFY_VIEW);
      context.waitTicks(SETTLE_TICKS);
      world.getConnection().waitForChunksRender();
      context.takeScreenshot("tool-7-built-on-plan");

      context.getInput().pressKey(clear);
      context.waitTicks(SETTLE_TICKS);
      context.takeScreenshot("tool-8-built");
      expect(context, "the clear key forgets the plan", session -> !session.hasStart());

      server.runCommand("tp @p 1.5 -56 0.5 -90 12");
      context.waitTicks(SETTLE_TICKS);
      world.getConnection().waitForChunksRender();
      context.takeScreenshot("tool-9-on-the-bridge");
    }
  }

  /** Two grass-topped stone banks, the far one three blocks higher, with a river between. */
  private static void buildRiverBanks(TestServerContext server) {
    server.runCommand("time set noon");
    server.runCommand("fill -8 -60 -4 0 " + LOW_BANK_TOP + " 4 minecraft:stone");
    server.runCommand(
        "fill -8 " + LOW_BANK_TOP + " -4 0 " + LOW_BANK_TOP + " 4 minecraft:grass_block");
    server.runCommand(
        "fill "
            + FAR_BANK_X
            + " -60 -4 "
            + (FAR_BANK_X + 8)
            + " "
            + HIGH_BANK_TOP
            + " 4"
            + " minecraft:stone");
    server.runCommand(
        "fill "
            + FAR_BANK_X
            + " "
            + HIGH_BANK_TOP
            + " -4 "
            + (FAR_BANK_X + 8)
            + " "
            + HIGH_BANK_TOP
            + " 4 minecraft:grass_block");
    server.runCommand("fill 1 -62 -6 " + (FAR_BANK_X - 1) + " -61 6 minecraft:water");
  }

  static void rightClick(ClientGameTestContext context) {
    context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
    context.waitTicks(SETTLE_TICKS);
  }

  static void ctrlScroll(ClientGameTestContext context, double amount) {
    context.getInput().holdKey(InputConstants.KEY_LCONTROL);
    context.getInput().scroll(amount);
    context.getInput().releaseKey(InputConstants.KEY_LCONTROL);
    context.waitTick();
  }

  /**
   * Places the deepest deck (steeper than slabs walk, so it has stairs) as {@code BridgeBlocks}
   * makes it, checks every stair's back faces the side a block higher, takes a picture and removes
   * it again.
   */
  private static void buildStairsAndCheckTheirBacks(
      ClientGameTestContext context, TestServerContext server) {
    BridgeBlocks blocks =
        context.computeOnClient(
            minecraft -> {
              PlanSession session = HangingBridgesClient.session();
              DeckPlan plan = session.plan();
              if (plan == null || !plan.hasStairs()) {
                throw new AssertionError("the deepest deck should need stairs: " + plan);
              }
              for (BridgeBlocks.PlacedBlock placed : BridgeBlocks.of(session, plan).blocks()) {
                if (placed.state().getBlock() instanceof StairBlock) {
                  expectBackFacesTheHigherSide(session, plan, placed);
                }
              }
              return BridgeBlocks.of(session, plan);
            });
    server.runOnServer(
        minecraftServer -> {
          for (BridgeBlocks.PlacedBlock placed : blocks.blocks()) {
            minecraftServer.overworld().setBlockAndUpdate(placed.pos(), placed.state());
          }
        });
    context.waitTicks(SETTLE_TICKS);
    context.takeScreenshot("tool-5b-stairs-built");
    server.runOnServer(
        minecraftServer -> {
          for (BridgeBlocks.PlacedBlock placed : blocks.blocks()) {
            minecraftServer
                .overworld()
                .setBlockAndUpdate(placed.pos(), Blocks.AIR.defaultBlockState());
          }
        });
  }

  /** The column behind a stair's front (opposite its {@code FACING}) is one block lower. */
  private static void expectBackFacesTheHigherSide(
      PlanSession session, DeckPlan plan, BridgeBlocks.PlacedBlock placed) {
    // Along the longer axis: a diagonal deck drifts sideways but its columns step along it.
    int distance =
        (placed.pos().getX() - session.startX()) * session.stepX()
            + (placed.pos().getZ() - session.startZ()) * session.stepZ();
    Direction back = placed.state().getValue(StairBlock.FACING);
    boolean backTowardEnd =
        back.getStepX() == session.stepX() && back.getStepZ() == session.stepZ();
    int front = backTowardEnd ? distance - 1 : distance + 1;
    int frontSurface =
        front == 0
            ? 0
            : front == plan.span()
                ? 2 * plan.heightDifference()
                : plan.surfaceHalfHeight(front - 1);
    if (frontSurface != plan.surfaceHalfHeight(distance - 1) - 2) {
      throw new AssertionError(
          "stairs at "
              + placed.pos()
              + " face "
              + back
              + " but their front is not a block lower: "
              + plan);
    }
  }

  static void expectWalkable(ClientGameTestContext context) {
    context.runOnClient(
        minecraft -> {
          DeckPlan plan = HangingBridgesClient.session().plan();
          if (plan == null || plan.jumpCount() != 0) {
            throw new AssertionError("the deck should always be walkable: " + plan);
          }
        });
  }

  static DeckShape shape(ClientGameTestContext context) {
    return context.computeOnClient(
        minecraft -> {
          DeckPlan plan = HangingBridgesClient.session().plan();
          if (plan == null) {
            throw new AssertionError("no plan");
          }
          return plan.shape();
        });
  }

  /** Left-clicks the panel's button labelled {@code label}. */
  static void clickButton(ClientGameTestContext context, String label) {
    clickAt(context, minecraft -> center(button(minecraft, label)));
  }

  static void clickAt(ClientGameTestContext context, GuiPoint point) {
    clickAt(context, point, InputConstants.MOUSE_BUTTON_LEFT);
  }

  /** Moves the cursor to a point in GUI pixels and clicks there, as a player's mouse would. */
  static void clickAt(ClientGameTestContext context, GuiPoint point, int mouseButton) {
    double[] window =
        context.computeOnClient(
            minecraft -> {
              int[] gui = point.at(minecraft);
              double scale =
                  (double) minecraft.getWindow().getScreenWidth()
                      / minecraft.getWindow().getGuiScaledWidth();
              return new double[] {(gui[0] + 0.5) * scale, (gui[1] + 0.5) * scale};
            });
    context.getInput().setCursorPos(window[0], window[1]);
    context.getInput().pressMouse(mouseButton);
    context.waitTick();
  }

  interface GuiPoint {
    int[] at(Minecraft minecraft);
  }

  static int[] center(AbstractWidget widget) {
    return new int[] {
      widget.getX() + widget.getWidth() / 2, widget.getY() + widget.getHeight() / 2
    };
  }

  static AbstractWidget button(Minecraft minecraft, String label) {
    for (GuiEventListener child : openScreen(minecraft).children()) {
      if (child instanceof AbstractWidget widget && widget.getMessage().getString().equals(label)) {
        return widget;
      }
    }
    throw new AssertionError("no button labelled " + label);
  }

  static <T> T widget(Minecraft minecraft, Class<T> type) {
    for (GuiEventListener child : openScreen(minecraft).children()) {
      if (type.isInstance(child)) {
        return type.cast(child);
      }
    }
    throw new AssertionError("no " + type.getSimpleName() + " on the edit panel");
  }

  private static Screen openScreen(Minecraft minecraft) {
    Screen screen = minecraft.gui.screen();
    if (screen == null) {
      throw new AssertionError("the edit panel is not open");
    }
    return screen;
  }

  interface SessionCheck {
    boolean holds(PlanSession session);
  }

  static void expect(ClientGameTestContext context, String what, SessionCheck check) {
    context.runOnClient(
        minecraft -> {
          if (!check.holds(HangingBridgesClient.session())) {
            throw new AssertionError("expected: " + what);
          }
        });
  }

  /** Binds one of the mod's unbound keys, as a player would in Controls. */
  private static KeyMapping bind(ClientGameTestContext context, String name, int keyCode) {
    return context.computeOnClient(
        minecraft -> {
          KeyMapping mapping = find(minecraft, name);
          mapping.setKey(InputConstants.Type.KEYBOARD.getOrCreate(keyCode));
          KeyMapping.resetMapping();
          return mapping;
        });
  }

  private static KeyMapping find(Minecraft minecraft, String name) {
    for (KeyMapping mapping : minecraft.options.keyMappings) {
      if (mapping.getName().equals(name)) {
        return mapping;
      }
    }
    throw new AssertionError("key mapping not registered: " + name);
  }
}
