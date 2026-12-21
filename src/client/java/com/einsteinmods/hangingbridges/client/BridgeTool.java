package com.einsteinmods.hangingbridges.client;

import com.einsteinmods.hangingbridges.client.litematica.LitematicaBridge;
import com.einsteinmods.hangingbridges.core.DeckPlan;
import com.einsteinmods.hangingbridges.core.EndsCheck;
import com.einsteinmods.hangingbridges.core.PlanSession;
import com.einsteinmods.hangingbridges.core.Reshape;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

/**
 * The wooden shovel as a bridge tool, like a selection wand: Ctrl + scroll picks the mode and a
 * right-click marks the start, marks the end, or opens the edit panel ({@link BridgeEditScreen}).
 * It starts {@link ToolMode#OFF}, a plain shovel; in any other mode its own right-click (making
 * paths) is blocked. Its left-click is always untouched.
 */
public final class BridgeTool {
  private static final String MESSAGE_PREFIX = "message." + HangingBridgesClient.MOD_ID + ".";

  /**
   * Below this share of the bridge's direction across the view, left/right follows the view depth.
   */
  private static final double SIDEWAYS_THRESHOLD = 0.2;

  private final PlanSession session;
  private final LitematicaBridge litematica;
  private ToolMode mode = ToolMode.OFF;

  /** Scroll not yet turned into mode steps: trackpads send many fractions per gesture. */
  private double pendingScroll;

  BridgeTool(PlanSession session, LitematicaBridge litematica) {
    this.session = session;
    this.litematica = litematica;
  }

  /** Whether the player holds the tool in the main hand: the guard every hook checks first. */
  public static boolean isHeld(@Nullable LocalPlayer player) {
    return player != null && player.getMainHandItem().is(Items.WOODEN_SHOVEL);
  }

  ToolMode mode() {
    return mode;
  }

  /** Whether the edit panel is open: one screen check, read per frame by the renderer. */
  public static boolean isEditing(Minecraft minecraft) {
    return minecraft.gui.screen() instanceof BridgeEditScreen;
  }

  /** Whether vanilla must not use the held item: true while the tool is in hand and not off. */
  public boolean blocksUse(Minecraft minecraft) {
    return mode != ToolMode.OFF && isHeld(minecraft.player);
  }

  /**
   * Ctrl + scroll while holding the tool in play changes the mode instead of the hotbar slot.
   *
   * @return true when the scroll was taken
   */
  public boolean onScroll(Minecraft minecraft, double scroll) {
    if (scroll == 0.0
        || minecraft.gui.screen() != null
        || !minecraft.hasControlDown()
        || !isHeld(minecraft.player)) {
      return false;
    }
    pendingScroll += scroll;
    int steps = (int) pendingScroll;
    if (steps == 0) {
      return true;
    }
    pendingScroll -= steps;
    // Scrolling down moves to the next mode, like the hotbar.
    mode = mode.cycled(-steps);
    return true;
  }

  /**
   * Start of each client tick: takes the right-clicks meant for the tool before vanilla reads them.
   */
  void onStartTick(Minecraft minecraft) {
    LocalPlayer player = minecraft.player;
    if (mode == ToolMode.OFF || minecraft.gui.screen() != null || !isHeld(player)) {
      return;
    }
    while (minecraft.options.keyUse.consumeClick()) {
      useTool(minecraft, player);
    }
  }

  /**
   * The edit panel's arrows: a negative depth raises the deck's middle, a positive one lowers it
   * (for a humpback, raising it means a higher peak); sideways moves that middle point toward that
   * side of the screen. A change that would need stairs the material lacks says so.
   */
  void reshape(Minecraft minecraft, int depthHalfBlocks, int screenSideways) {
    LocalPlayer player = minecraft.player;
    Reshape result = Reshape.TAKEN;
    if (depthHalfBlocks != 0) {
      result = session.adjustDepth(depthHalfBlocks * session.type().heightSign());
    }
    if (screenSideways != 0 && player != null) {
      result = session.moveBottom(screenSideways * alongBridgeToTheRight(player));
    }
    if (result == Reshape.NEEDS_STAIRS && player != null) {
      player.sendOverlayMessage(Component.translatable(MESSAGE_PREFIX + "no_stairs"));
    }
  }

  private void useTool(Minecraft minecraft, LocalPlayer player) {
    switch (mode) {
      case OFF -> {
        // Unreachable: onStartTick leaves the clicks to vanilla while off.
      }
      case MARK_START -> mark(minecraft, player, true);
      case MARK_END -> mark(minecraft, player, false);
      case MODIFY -> openEditPanel(minecraft, player);
    }
  }

  private void mark(Minecraft minecraft, LocalPlayer player, boolean start) {
    if (!(minecraft.hitResult instanceof BlockHitResult hit)
        || hit.getType() != HitResult.Type.BLOCK) {
      player.sendOverlayMessage(Component.translatable(MESSAGE_PREFIX + "look_at_block"));
      return;
    }
    BlockPos pos = hit.getBlockPos();
    EndsCheck check =
        start
            ? session.markStart(pos.getX(), pos.getY(), pos.getZ())
            : session.markEnd(pos.getX(), pos.getY(), pos.getZ());
    if (check != EndsCheck.VALID) {
      player.sendOverlayMessage(
          Component.translatable(MESSAGE_PREFIX + "ends." + check.name().toLowerCase(Locale.ROOT)));
      return;
    }
    DeckPlan plan = session.plan();
    if (plan == null) {
      player.sendOverlayMessage(Component.translatable(MESSAGE_PREFIX + "start_marked"));
    } else {
      player.sendOverlayMessage(
          Component.translatable(
              MESSAGE_PREFIX + "plan", plan.columnCount(), Math.abs(plan.heightDifference())));
    }
  }

  private void openEditPanel(Minecraft minecraft, LocalPlayer player) {
    if (session.plan() == null) {
      player.sendOverlayMessage(Component.translatable(MESSAGE_PREFIX + "no_plan"));
      return;
    }
    minecraft.gui.setScreen(new BridgeEditScreen(session, this, litematica));
  }

  /**
   * Adds (positive) or removes (negative) deck rows on one side as seen on screen.
   *
   * @param screenSide -1 for the left of the screen, +1 for the right
   */
  void widenSideways(Minecraft minecraft, int screenSide, int rows) {
    if (screenSide * deckRightToTheRight(minecraft) > 0) {
      session.widenRight(rows);
    } else {
      session.widenLeft(rows);
    }
  }

  /**
   * +1 when the deck's right side (looking from its start to its end) is on the right of the
   * screen, -1 when on the left. Looking at the bridge side-on, "right" means away from the player.
   */
  int deckRightToTheRight(Minecraft minecraft) {
    LocalPlayer player = minecraft.player;
    return player == null ? 1 : towardTheRight(player, -session.stepZ(), session.stepX());
  }

  /**
   * +1 when moving toward the bridge's end goes to the right on screen, -1 when to the left. When
   * the bridge runs into the screen, "right" means away from the player.
   */
  private int alongBridgeToTheRight(LocalPlayer player) {
    return towardTheRight(player, session.stepX(), session.stepZ());
  }

  /**
   * +1 when the horizontal direction ({@code directionX}, {@code directionZ}) points to the right
   * on screen, -1 when to the left; when it points into or out of the screen, +1 means away from
   * the player.
   */
  private static int towardTheRight(LocalPlayer player, int directionX, int directionZ) {
    float yawRadians = player.getYRot() * Mth.DEG_TO_RAD;
    double rightX = -Mth.cos(yawRadians);
    double rightZ = -Mth.sin(yawRadians);
    double sideways = rightX * directionX + rightZ * directionZ;
    if (Math.abs(sideways) >= SIDEWAYS_THRESHOLD) {
      return sideways > 0.0 ? 1 : -1;
    }
    double forwardX = -Mth.sin(yawRadians);
    double forwardZ = Mth.cos(yawRadians);
    return forwardX * directionX + forwardZ * directionZ >= 0.0 ? 1 : -1;
  }
}
