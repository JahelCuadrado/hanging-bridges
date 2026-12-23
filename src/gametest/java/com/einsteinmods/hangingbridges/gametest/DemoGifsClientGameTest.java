package com.einsteinmods.hangingbridges.gametest;

import com.einsteinmods.hangingbridges.client.HangingBridgesClient;
import com.einsteinmods.hangingbridges.core.DeckPlan;
import com.einsteinmods.hangingbridges.core.PlanSession;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * Dev only, never in the jar nor in {@code build}: records the mod page's demo GIFs with {@code
 * ./gradlew --no-daemon recordDemoGifs}, over the best real mountain gap of the seed the mountain
 * pictures use ({@link MountainBridgesClientGameTest}). It plays the tool with real input (Ctrl +
 * scroll, right-clicks, the panel's buttons under a drawn pointer) and saves one screenshot per
 * frame into {@code -Dhangingbridges.demoFramesDir} ({@code <dir>/<gif>/0000.png}...); {@code
 * src/gametest/encode-demo-gifs.sh} turns each folder into a GIF. While recording, every other
 * client GameTest skips itself ({@link #recording}).
 */
public final class DemoGifsClientGameTest implements FabricClientGameTest {
  private static final String FRAMES_PROPERTY = "hangingbridges.demoFramesDir";
  private static final String SEED = "2026";
  private static final int SETTLE_TICKS = 200;
  private static final String WOOD_SLAB = "minecraft:spruce_slab";

  /** Off → mark start, mark start → mark end, mark end → modify: one Ctrl + scroll step each. */
  private static final double NEXT_MODE = -1;

  /** Where the player stands to click an end: back from it and above it, in blocks. */
  private static final double[] CLICK_BACKS = {3.0, 3.5, 2.5, 2.0, 1.5, 1.0};

  private static final double[] CLICK_EYES_ABOVE = {3.0, 2.5, 3.5, 2.0, 4.0};

  /** With the panel open (it covers the right of the screen), the view turns right this much. */
  private static final float PANEL_TURN_DEGREES = 14.0F;

  private static final float PANEL_TILT_DEGREES = 6.0F;

  /** How much higher than the ends the flight across goes at its middle. */
  private static final double FLIGHT_LIFT = 10.0;

  private static final int FLIGHT_FRAMES = 45;
  private static final int TO_SIDE_VIEW_FRAMES = 30;
  private static final int MOVE_POINTER_FRAMES = 8;

  /** Most ↓ clicks before stairs must show, and a few more after. */
  private static final int MAX_DEPTH_CLICKS = 120;

  private static final int MORE_DEPTH_CLICKS = 10;
  private static final int SLIDE_CLICKS = 5;
  private static final int ORBIT_FRAMES = 60;
  private static final double ORBIT_DEGREES = 25.0;
  private static final double EYE_HEIGHT = 1.62;

  /** Pointer drawn while recording, one string per GUI pixel row ('#' outline, '.' fill). */
  private static final String[] CURSOR_ROWS = {
    "#", "##", "#.#", "#..#", "#...#", "#....#", "#.....#", "#..####", "#.#", "##", "#",
  };

  private static final int CURSOR_OUTLINE = 0xFF000000;
  private static final int CURSOR_FILL = 0xFFFFFFFF;

  private static volatile boolean cursorShown;

  private @Nullable Path gifDir;
  private @Nullable TestServerContext server;
  private int frame;

  /** Whether this run records the demo GIFs (the other client GameTests then skip). */
  static boolean recording() {
    return System.getProperty(FRAMES_PROPERTY) != null;
  }

  @Override
  public void runTest(ClientGameTestContext context) {
    if (!recording()) {
      return;
    }
    Path framesRoot = Path.of(System.getProperty(FRAMES_PROPERTY));
    context.runOnClient(
        minecraft ->
            ScreenEvents.AFTER_INIT.register(
                (client, screen, width, height) ->
                    ScreenEvents.afterExtract(screen)
                        .register(DemoGifsClientGameTest::drawCursor)));
    try (TestSingleplayerContext world =
        context
            .worldBuilder()
            .setUseConsistentSettings(false)
            .adjustSettings(
                settings -> {
                  settings.setSeed(SEED);
                  settings.setGenerateStructures(false);
                })
            .create()) {
      TestServerContext server = world.getServer();
      this.server = server;
      server.runCommand("gamemode creative @p");
      server.runCommand("time set 6000");
      server.runCommand("weather clear");
      List<MountainBridgesClientGameTest.Gap> gaps =
          server.computeOnServer(
              minecraftServer ->
                  MountainBridgesClientGameTest.findGaps(minecraftServer.overworld()));
      if (gaps.isEmpty()) {
        throw new AssertionError("no mountain gap found near seed " + SEED);
      }
      MountainBridgesClientGameTest.Gap gap =
          server.computeOnServer(
              minecraftServer ->
                  MountainBridgesClientGameTest.onSurface(
                      minecraftServer.overworld(), gaps.getFirst()));
      // Grass and flowers on an end would take the click instead of the bank block.
      for (int[] end :
          new int[][] {
            {gap.startX(), gap.startY(), gap.startZ()}, {gap.endX(), gap.endY(), gap.endZ()}
          }) {
        server.runCommand(
            String.format(
                Locale.ROOT,
                "fill %d %d %d %d %d %d air replace #minecraft:replaceable",
                end[0] - 1,
                end[1] + 1,
                end[2] - 1,
                end[0] + 1,
                end[1] + 2,
                end[2] + 1));
      }
      double[] sideView = parseTeleport(MountainBridgesClientGameTest.cameraCommand(server, gap));
      server.runOnServer(
          minecraftServer -> {
            var player = minecraftServer.getPlayerList().getPlayers().getFirst();
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.getInventory().setItem(0, new ItemStack(Items.WOODEN_SHOVEL));
            player.getInventory().setSelectedSlot(0);
          });
      context.runOnClient(
          minecraft -> {
            PlanSession session = HangingBridgesClient.session();
            session.clear();
            session.setMaterial(WOOD_SLAB, true);
          });

      // Off camera: stand behind the start, so the first frame already shows the gap.
      double alongX = Integer.signum(gap.endX() - gap.startX());
      double alongZ = Integer.signum(gap.endZ() - gap.startZ());
      double[] startTarget = {gap.startX() + 0.5, gap.startY() + 1.0, gap.startZ() + 0.5};
      double[] endTarget = {gap.endX() + 0.5, gap.endY() + 1.0, gap.endZ() + 0.5};
      // Off camera: where a click hits each end exactly, from behind the start and, for the
      // end, from over the gap, as a player flying across would.
      lookAt(
          new double[] {
            startTarget[0] - alongX * 3, startTarget[1] + 3, startTarget[2] - alongZ * 3
          },
          startTarget);
      context.waitTicks(SETTLE_TICKS);
      world.getConnection().waitForChunksRender();
      double[] atEnd =
          aimPoint(context, endTarget, alongX, alongZ, gap.endX(), gap.endY(), gap.endZ());
      double[] atStart =
          aimPoint(context, startTarget, alongX, alongZ, gap.startX(), gap.startY(), gap.startZ());
      context.waitTicks(SETTLE_TICKS / 4);

      startGif(framesRoot, "mark-the-ends");
      markTheEnds(context, gap, atStart, startTarget, atEnd, endTarget, sideView);

      startGif(framesRoot, "bridge-types");
      bridgeTypes(context, sideView);

      startGif(framesRoot, "shape-it");
      shapeIt(context);

      startGif(framesRoot, "litematica");
      litematica(context, sideView);
      stopGif();
    }
  }

  /** Mark start on one rim, fly across, mark end on the other: the plan appears. */
  private void markTheEnds(
      ClientGameTestContext context,
      MountainBridgesClientGameTest.Gap gap,
      double[] atStart,
      double[] startTarget,
      double[] atEnd,
      double[] endTarget,
      double[] sideView) {
    frames(context, 12);
    BridgeWalkthroughClientGameTest.ctrlScroll(context, NEXT_MODE);
    frames(context, 15);
    rightClick(context);
    frames(context, 20);
    // Across the gap, a little above the rims, looking ahead at the far end.
    for (int step = 1; step <= FLIGHT_FRAMES; step++) {
      double t = ease(step / (double) FLIGHT_FRAMES);
      double lift = Math.sin(Math.PI * t) * FLIGHT_LIFT;
      double[] eye = {
        atStart[0] + (atEnd[0] - atStart[0]) * t,
        atStart[1] + (atEnd[1] - atStart[1]) * t + lift,
        atStart[2] + (atEnd[2] - atStart[2]) * t
      };
      double[] target = {
        startTarget[0] + (endTarget[0] - startTarget[0]) * Math.min(1.0, t * 1.5),
        endTarget[1] + 2.0 * (1.0 - t),
        startTarget[2] + (endTarget[2] - startTarget[2]) * Math.min(1.0, t * 1.5)
      };
      lookAt(eye, target);
      context.waitTick();
      frame(context);
    }
    frames(context, 8);
    BridgeWalkthroughClientGameTest.ctrlScroll(context, NEXT_MODE);
    frames(context, 15);
    rightClick(context);
    if (context.computeOnClient(minecraft -> HangingBridgesClient.session().plan()) == null) {
      throw new AssertionError("marking the far rim should plan a bridge: " + gap);
    }
    frames(context, 25);
    glideTo(context, sideView, TO_SIDE_VIEW_FRAMES);
    frames(context, 25);
  }

  /** Modify mode, the panel opens over the running game, and Type goes through every kind. */
  private void bridgeTypes(ClientGameTestContext context, double[] sideView) {
    BridgeWalkthroughClientGameTest.ctrlScroll(context, NEXT_MODE);
    frames(context, 8);
    double[] panelView = {
      sideView[0],
      sideView[1],
      sideView[2],
      sideView[3] + PANEL_TURN_DEGREES,
      sideView[4] + PANEL_TILT_DEGREES
    };
    glideTo(context, panelView, 12);
    rightClick(context);
    frames(context, 10);
    for (String type : List.of("Type: Hanging", "Type: Humpback", "Type: Arch")) {
      moveToButton(context, type, 0);
      click(context);
      frames(context, 22);
    }
  }

  /** Deeper until stairs show, the lowest point slid both ways, one more row on each side. */
  private void shapeIt(ClientGameTestContext context) {
    moveToButton(context, "↓", 0);
    for (int clicks = 0; clicks < MAX_DEPTH_CLICKS && !hasStairs(context); clicks++) {
      click(context);
    }
    if (!hasStairs(context)) {
      throw new AssertionError("the deck should reach stairs");
    }
    for (int clicks = 0; clicks < MORE_DEPTH_CLICKS; clicks++) {
      click(context);
      frame(context);
    }
    frames(context, 15);
    moveToButton(context, "←", 0);
    for (int clicks = 0; clicks < SLIDE_CLICKS; clicks++) {
      click(context);
      frames(context, 2);
    }
    moveToButton(context, "→", 0);
    for (int clicks = 0; clicks < 2 * SLIDE_CLICKS; clicks++) {
      click(context);
      frames(context, 2);
    }
    frames(context, 10);
    moveToButton(context, "+", 0);
    click(context);
    frames(context, 10);
    moveToButton(context, "+", 1);
    click(context);
    frames(context, 25);
  }

  /** Save and place, then remove the plan: Litematica's own preview stays where it goes. */
  private void litematica(ClientGameTestContext context, double[] sideView) {
    moveToButton(context, "Save and place", 0);
    click(context);
    frames(context, 30);
    moveToButton(context, "Remove bridge", 0);
    click(context);
    frames(context, 10);
    cursorShown = false;
    // A slow turn around the gap's middle, so the schematic reads as 3D.
    double[] look = lookTarget(sideView);
    for (int step = 1; step <= ORBIT_FRAMES; step++) {
      double angle = Math.toRadians(ORBIT_DEGREES * step / ORBIT_FRAMES);
      double dx = sideView[0] - look[0];
      double dz = sideView[2] - look[2];
      double[] eye = {
        look[0] + dx * Math.cos(angle) - dz * Math.sin(angle),
        sideView[1] + EYE_HEIGHT,
        look[2] + dx * Math.sin(angle) + dz * Math.cos(angle)
      };
      lookAt(eye, look);
      context.waitTick();
      frame(context);
    }
  }

  /**
   * An eye point that aims exactly at {@code target}'s block from behind it along the bridge
   * (negative {@code along} for the start), trying a few distances and heights; the player is left
   * there.
   */
  private double[] aimPoint(
      ClientGameTestContext context,
      double[] target,
      double alongX,
      double alongZ,
      int blockX,
      int blockY,
      int blockZ) {
    boolean isStart = blockX + 0.5 == target[0] && blockZ + 0.5 == target[2];
    for (double back : CLICK_BACKS) {
      for (double up : CLICK_EYES_ABOVE) {
        double[] eye = {target[0] - alongX * back, target[1] + up, target[2] - alongZ * back};
        lookAt(eye, target);
        context.waitTicks(3);
        boolean hits =
            context.computeOnClient(
                minecraft ->
                    minecraft.hitResult instanceof BlockHitResult hit
                        && hit.getBlockPos().getX() == blockX
                        && hit.getBlockPos().getY() == blockY
                        && hit.getBlockPos().getZ() == blockZ);
        if (hits) {
          return eye;
        }
      }
    }
    String last =
        context.computeOnClient(
            minecraft ->
                String.valueOf(
                    minecraft.hitResult instanceof BlockHitResult hit
                        ? hit.getBlockPos()
                        : minecraft.hitResult));
    throw new AssertionError(
        "last aim hit "
            + last
            + "; no point aims at "
            + blockX
            + " "
            + blockY
            + " "
            + blockZ
            + " (start "
            + isStart
            + ")");
  }

  private static boolean hasStairs(ClientGameTestContext context) {
    return context.computeOnClient(
        minecraft -> {
          DeckPlan plan = HangingBridgesClient.session().plan();
          return plan != null && plan.hasStairs();
        });
  }

  // ---------------------------------------------------------------------------------------------
  // Camera
  // ---------------------------------------------------------------------------------------------

  /** {@code tp @p x y z yaw pitch} as {x, feetY, z, yaw, pitch}. */
  private static double[] parseTeleport(String command) {
    String[] parts = command.trim().split(" +");
    double[] values = new double[5];
    for (int index = 0; index < values.length; index++) {
      values[index] = Double.parseDouble(parts[index + 2]);
    }
    return values;
  }

  /** The point a side view looks at: along its yaw and pitch, as far as the gap's middle. */
  private static double[] lookTarget(double[] view) {
    double yaw = Math.toRadians(view[3]);
    double pitch = Math.toRadians(view[4]);
    double distance = 40.0;
    return new double[] {
      view[0] - Math.sin(yaw) * Math.cos(pitch) * distance,
      view[1] + EYE_HEIGHT - Math.sin(pitch) * distance,
      view[2] + Math.cos(yaw) * Math.cos(pitch) * distance
    };
  }

  private void lookAt(double[] eye, double[] target) {
    double dx = target[0] - eye[0];
    double dy = target[1] - eye[1];
    double dz = target[2] - eye[2];
    float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
    float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
    place(eye[0], eye[1] - EYE_HEIGHT, eye[2], yaw, pitch);
  }

  /** Teleports the player (the server owns its position, so clicks hit what the frame shows). */
  private void place(double x, double feetY, double z, float yaw, float pitch) {
    TestServerContext current = server;
    if (current == null) {
      throw new AssertionError("no world");
    }
    current.runCommand(
        String.format(Locale.ROOT, "tp @p %.3f %.3f %.3f %.2f %.2f", x, feetY, z, yaw, pitch));
  }

  /** Eases the camera from where it is to a {@code tp} view over {@code steps} frames. */
  private void glideTo(ClientGameTestContext context, double[] view, int steps) {
    double[] from =
        context.computeOnClient(
            minecraft -> {
              LocalPlayer player = minecraft.player;
              if (player == null) {
                throw new AssertionError("no player");
              }
              return new double[] {
                player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot()
              };
            });
    double turn = ((view[3] - from[3]) % 360.0 + 540.0) % 360.0 - 180.0;
    for (int step = 1; step <= steps; step++) {
      double t = ease(step / (double) steps);
      place(
          from[0] + (view[0] - from[0]) * t,
          from[1] + (view[1] - from[1]) * t,
          from[2] + (view[2] - from[2]) * t,
          (float) (from[3] + turn * t),
          (float) (from[4] + (view[4] - from[4]) * t));
      context.waitTick();
      frame(context);
    }
  }

  // ---------------------------------------------------------------------------------------------
  // Recording and input
  // ---------------------------------------------------------------------------------------------

  private void startGif(Path framesRoot, String name) {
    Path dir = framesRoot.resolve(name);
    try {
      Files.createDirectories(dir);
      try (var old = Files.list(dir)) {
        for (Path file : old.toList()) {
          Files.delete(file);
        }
      }
    } catch (IOException failure) {
      throw new AssertionError("cannot prepare " + dir, failure);
    }
    gifDir = dir;
    frame = 0;
    cursorShown = true;
  }

  private void stopGif() {
    gifDir = null;
    cursorShown = false;
  }

  /** One GIF frame: a screenshot of what shows now. */
  private void frame(ClientGameTestContext context) {
    Path dir = gifDir;
    if (dir == null) {
      context.waitTick();
      return;
    }
    context.takeScreenshot(
        TestScreenshotOptions.of(String.format(Locale.ROOT, "%04d", frame++))
            .disableCounterPrefix()
            .withDestinationDir(dir));
  }

  private void frames(ClientGameTestContext context, int count) {
    for (int index = 0; index < count; index++) {
      context.waitTick();
      frame(context);
    }
  }

  private void rightClick(ClientGameTestContext context) {
    context.waitTick();
    String aimed =
        context.computeOnClient(
            minecraft ->
                String.valueOf(
                    minecraft.hitResult instanceof BlockHitResult hit
                        ? hit.getBlockPos()
                        : minecraft.hitResult));
    System.out.println("Demo right-click at " + aimed);
    context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
    frame(context);
  }

  private void click(ClientGameTestContext context) {
    context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    frame(context);
  }

  /** Eases the pointer onto the {@code index}-th button labelled {@code label}. */
  private void moveToButton(ClientGameTestContext context, String label, int index) {
    double[] target =
        context.computeOnClient(
            minecraft -> {
              AbstractWidget widget = buttons(minecraft, label).get(index);
              return new double[] {
                widget.getX() + widget.getWidth() / 2.0, widget.getY() + widget.getHeight() / 2.0
              };
            });
    double[] start =
        context.computeOnClient(
            minecraft ->
                new double[] {
                  minecraft.mouseHandler.getScaledXPos(minecraft.getWindow()),
                  minecraft.mouseHandler.getScaledYPos(minecraft.getWindow())
                });
    double scale =
        context.computeOnClient(
            minecraft ->
                (double) minecraft.getWindow().getScreenWidth()
                    / minecraft.getWindow().getGuiScaledWidth());
    for (int step = 1; step <= MOVE_POINTER_FRAMES; step++) {
      double t = ease(step / (double) MOVE_POINTER_FRAMES);
      context
          .getInput()
          .setCursorPos(
              (start[0] + (target[0] - start[0]) * t) * scale,
              (start[1] + (target[1] - start[1]) * t) * scale);
      context.waitTick();
      frame(context);
    }
  }

  private static List<AbstractWidget> buttons(Minecraft minecraft, String label) {
    Screen screen = minecraft.gui.screen();
    List<AbstractWidget> found = new ArrayList<>();
    if (screen != null) {
      for (GuiEventListener child : screen.children()) {
        if (child instanceof AbstractWidget widget
            && widget.isVisible()
            && widget.getMessage().getString().equals(label)) {
          found.add(widget);
        }
      }
    }
    if (found.isEmpty()) {
      throw new AssertionError("no button " + label + " on " + screen);
    }
    return found;
  }

  private static double ease(double t) {
    return t * t * (3 - 2 * t);
  }

  /** The recorded pointer: an arrow at the mouse, over everything the screen drew. */
  private static void drawCursor(Screen screen, GuiGraphicsExtractor graphics) {
    if (!cursorShown) {
      return;
    }
    Minecraft client = Minecraft.getInstance();
    int mouseX = (int) client.mouseHandler.getScaledXPos(client.getWindow());
    int mouseY = (int) client.mouseHandler.getScaledYPos(client.getWindow());
    graphics.nextStratum();
    for (int row = 0; row < CURSOR_ROWS.length; row++) {
      String pixels = CURSOR_ROWS[row];
      for (int column = 0; column < pixels.length(); column++) {
        int color = pixels.charAt(column) == '#' ? CURSOR_OUTLINE : CURSOR_FILL;
        graphics.fill(mouseX + column, mouseY + row, mouseX + column + 1, mouseY + row + 1, color);
      }
    }
  }
}
