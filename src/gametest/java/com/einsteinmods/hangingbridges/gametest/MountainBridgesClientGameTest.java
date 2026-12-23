package com.einsteinmods.hangingbridges.gametest;

import com.einsteinmods.hangingbridges.client.BridgeBlocks;
import com.einsteinmods.hangingbridges.client.HangingBridgesClient;
import com.einsteinmods.hangingbridges.core.BridgeType;
import com.einsteinmods.hangingbridges.core.DeckPlan;
import com.einsteinmods.hangingbridges.core.EndsCheck;
import com.einsteinmods.hangingbridges.core.PlanSession;
import com.einsteinmods.hangingbridges.core.Reshape;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Dev-only pictures of big bridges over real generated mountain valleys: finds the two best gaps
 * between high ground near a fixed seed, then builds each bridge type across them in turn and
 * screenshots it from the side, HUD hidden. Over the best gap it also pictures the ghost plan
 * alone, the deepest hanging deck (stairs where slabs would need a jump), a diagonal bridge to a
 * point further along the far rim, and the edit panel open over the plan. Slow (mountain terrain at
 * a long view distance), so it runs only with the environment variable {@value #ENABLE_ENV} set to
 * {@code true}; saved as {@code build/run/clientGameTest/screenshots/*_mountain-*.png}.
 */
public final class MountainBridgesClientGameTest implements FabricClientGameTest {
  private static final String ENABLE_ENV = "HANGING_BRIDGES_MOUNTAINS";
  private static final String SEED = "2026";
  private static final int IMAGE_WIDTH = 1920;
  private static final int IMAGE_HEIGHT = 1080;
  private static final int RENDER_DISTANCE = 12;
  private static final int SETTLE_TICKS = 300;

  /** Search area around the origin, and the grid step of the first coarse pass. */
  private static final int SEARCH_RADIUS = 1536;

  private static final int GRID_STEP = 4;

  private static final int MIN_SPAN = 32;
  private static final int MAX_SPAN = 96;
  private static final int MIN_RIM_HEIGHT = 100;
  private static final int MIN_DROP = 30;
  private static final int MIN_RIDGE_BELOW_RIM = 12;
  private static final int BEST_SPAN = 72;
  private static final int MAX_RIM_DIFFERENCE = 8;

  /** A rim cell drops by more than this into the gap right next to it. */
  private static final int RIM_EDGE_DROP = 3;

  private static final int GAPS = 3;
  private static final int GAP_SEPARATION = 200;

  private static final int DECK_ROWS_EACH_SIDE = 1;
  private static final String WOOD_SLAB = "minecraft:spruce_slab";
  private static final String STONE_SLAB = "minecraft:stone_brick_slab";
  private static final double EYE_HEIGHT = 1.62;

  /** Most ↓ presses tried for the deepest deck; stops earlier once a press is refused. */
  private static final int MAX_DEPTH_PRESSES = 400;

  /** Blocks along the far rim tried for the diagonal's end, best first. */
  private static final int[] DIAGONAL_SHIFTS = {32, -32, 28, -28, 24, -24, 20, -20, 16, -16};

  /** How much higher or lower than the straight end the diagonal's end may sit. */
  private static final int DIAGONAL_MAX_HEIGHT_CHANGE = 6;

  /** Looking down on the diagonal: height above its higher end, and pitch. */
  private static final int DIAGONAL_CAMERA_HEIGHT = 35;

  private static final float DIAGONAL_CAMERA_PITCH = 60.0F;

  /** Off → mark start → mark end → modify, one Ctrl + scroll step each. */
  private static final int STEPS_TO_MODIFY = 3;

  private static final double MIN_CAMERA_DISTANCE = 30.0;
  private static final double CAMERA_DISTANCE_PER_SPAN = 0.7;
  private static final double[] CAMERA_ANGLES = {0.0, -20.0, 20.0, -40.0, 40.0};
  private static final double CAMERA_GROUND_CLEARANCE = 3.0;
  private static final int SIGHT_SAMPLES = 48;

  /** Terrain this close to the bridge (fraction of the way) may hide only the rims' edges. */
  private static final double SIGHT_IGNORED_NEAR_TARGET = 0.85;

  /** Margin over noise heights, for trees and the real surface's details. */
  private static final double SIGHT_CLEARANCE = 5.0;

  /** Look down on the bridge at least this much (height gained per block of distance). */
  private static final double MIN_CAMERA_RISE_PER_DISTANCE = 0.15;

  /** Two rim points on one grid line, in block coordinates, with their top solid block. */
  record Gap(int startX, int startY, int startZ, int endX, int endY, int endZ, int score) {
    int span() {
      return Math.abs(endX - startX) + Math.abs(endZ - startZ);
    }

    int middleX() {
      return (startX + endX) / 2;
    }

    int middleZ() {
      return (startZ + endZ) / 2;
    }
  }

  @Override
  public void runTest(ClientGameTestContext context) {
    if (DemoGifsClientGameTest.recording()) {
      return;
    }
    if (!Boolean.parseBoolean(System.getenv(ENABLE_ENV))) {
      return;
    }
    context.getInput().resizeWindow(IMAGE_WIDTH, IMAGE_HEIGHT);
    context.runOnClient(minecraft -> minecraft.options.renderDistance().set(RENDER_DISTANCE));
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
      server.runCommand("gamemode creative @p");
      server.runCommand("time set 6000");
      server.runCommand("weather clear");
      List<Gap> gaps =
          server.computeOnServer(minecraftServer -> findGaps(minecraftServer.overworld()));
      if (gaps.isEmpty()) {
        throw new AssertionError("no mountain gap found near seed " + SEED);
      }
      context.runOnClient(
          minecraft -> {
            // Earlier tests may leave rows behind: start from one row, then widen evenly.
            PlanSession session = HangingBridgesClient.session();
            session.widenLeft(-session.width().leftRows());
            session.widenRight(-session.width().rightRows());
            session.widenLeft(DECK_ROWS_EACH_SIDE);
            session.widenRight(DECK_ROWS_EACH_SIDE);
          });
      for (int index = 0; index < gaps.size(); index++) {
        Gap coarse = gaps.get(index);
        // Generates the chunks around the gap, so the ends sit on the real surface.
        Gap gap =
            server.computeOnServer(
                minecraftServer -> onSurface(minecraftServer.overworld(), coarse));
        System.out.println("Mountain gap " + (index + 1) + ": " + gap);
        server.runCommand(cameraCommand(server, gap));
        server.runOnServer(
            minecraftServer -> {
              var player = minecraftServer.getPlayerList().getPlayers().getFirst();
              player.getAbilities().flying = true;
              player.onUpdateAbilities();
            });
        context.waitTicks(SETTLE_TICKS);
        for (BridgeType type : BridgeType.values()) {
          buildAndShoot(
              context,
              server,
              gap,
              type,
              session -> {},
              "mountain-" + (index + 1) + "-" + name(type));
        }
        if (index == 0) {
          featurePictures(context, server, gap);
        }
      }
      context.runOnClient(
          minecraft -> {
            PlanSession session = HangingBridgesClient.session();
            session.clear();
            session.widenLeft(-DECK_ROWS_EACH_SIDE);
            session.widenRight(-DECK_ROWS_EACH_SIDE);
            session.setMaterial(PlanSession.DEFAULT_MATERIAL_SLAB_ID, true);
            session.setType(BridgeType.HANGING);
          });
    }
  }

  /** The plan alone, the deepest deck with stairs, a diagonal bridge and the open edit panel. */
  private static void featurePictures(
      ClientGameTestContext context, TestServerContext server, Gap gap) {
    planOnly(context, gap, BridgeType.HANGING);
    context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
    context.waitTicks(SETTLE_TICKS / 3);
    context.takeScreenshot("mountain-1-feature-plan");
    context.runOnClient(minecraft -> minecraft.gui.hud.toggle());

    buildAndShoot(
        context,
        server,
        gap,
        BridgeType.HANGING,
        MountainBridgesClientGameTest::deepest,
        "mountain-1-feature-stairs");

    Gap diagonal = diagonalGap(context, server, gap);
    System.out.println("Mountain diagonal: " + diagonal);
    // From above, back from the middle along the straight bridge's side, so the slant shows.
    double middleX = (diagonal.startX() + diagonal.endX()) / 2.0 + 0.5;
    double middleZ = (diagonal.startZ() + diagonal.endZ()) / 2.0 + 0.5;
    double eye = Math.max(diagonal.startY(), diagonal.endY()) + DIAGONAL_CAMERA_HEIGHT;
    double back =
        (eye - Math.min(diagonal.startY(), diagonal.endY()))
            / Math.tan(Math.toRadians(DIAGONAL_CAMERA_PITCH));
    int alongX = Integer.signum(gap.endX() - gap.startX());
    int alongZ = Integer.signum(gap.endZ() - gap.startZ());
    // Behind the middle, on the side the end drifted away from, facing across the valley.
    double cameraX = middleX + alongZ * back;
    double cameraZ = middleZ - alongX * back;
    float yaw = (float) Math.toDegrees(Math.atan2(-(middleX - cameraX), middleZ - cameraZ));
    server.runCommand(
        String.format(
            Locale.ROOT,
            "tp @p %.2f %.2f %.2f %.1f %.1f",
            cameraX,
            eye - EYE_HEIGHT,
            cameraZ,
            yaw,
            DIAGONAL_CAMERA_PITCH));
    context.waitTicks(SETTLE_TICKS);
    buildAndShoot(
        context,
        server,
        diagonal,
        BridgeType.HANGING,
        session -> {},
        "mountain-1-feature-diagonal");

    // The edit panel over the plan, game running behind it: shovel in hand, modify mode.
    server.runCommand(cameraCommand(server, gap));
    context.waitTicks(SETTLE_TICKS);
    planOnly(context, gap, BridgeType.HANGING);
    server.runOnServer(
        minecraftServer -> {
          var player = minecraftServer.getPlayerList().getPlayers().getFirst();
          player.getInventory().setItem(0, new ItemStack(Items.WOODEN_SHOVEL));
          player.getInventory().setSelectedSlot(0);
        });
    context.waitTicks(SETTLE_TICKS / 10);
    for (int step = 0; step < STEPS_TO_MODIFY; step++) {
      BridgeWalkthroughClientGameTest.ctrlScroll(context, -1);
    }
    BridgeWalkthroughClientGameTest.rightClick(context);
    context.waitTicks(SETTLE_TICKS / 10);
    context.takeScreenshot("mountain-1-feature-panel");
    context.getInput().pressKey(InputConstants.KEY_ESCAPE);
    BridgeWalkthroughClientGameTest.ctrlScroll(context, -1);
    context.runOnClient(minecraft -> HangingBridgesClient.session().clear());
  }

  /** Marks the gap and leaves the plan's outlines showing. */
  private static void planOnly(ClientGameTestContext context, Gap gap, BridgeType type) {
    context.runOnClient(
        minecraft -> {
          PlanSession session = HangingBridgesClient.session();
          session.setMaterial(WOOD_SLAB, true);
          session.markStart(gap.startX(), gap.startY(), gap.startZ());
          if (session.markEnd(gap.endX(), gap.endY(), gap.endZ()) != EndsCheck.VALID) {
            throw new AssertionError("mountain gap should plan a bridge: " + gap);
          }
          session.setType(type);
        });
  }

  /** Lowers the deck press by press until a press is refused. */
  private static void deepest(PlanSession session) {
    for (int press = 0; press < MAX_DEPTH_PRESSES; press++) {
      if (session.adjustDepth(1) != Reshape.TAKEN) {
        break;
      }
    }
    DeckPlan plan = session.plan();
    if (plan == null || !plan.hasStairs()) {
      throw new AssertionError("the deepest deck should have stairs: " + plan);
    }
  }

  /**
   * The same start, with the end moved along the far rim (sideways to the straight bridge) to a
   * point about as high: a diagonal over the same valley.
   */
  private static Gap diagonalGap(ClientGameTestContext context, TestServerContext server, Gap gap) {
    int alongX = Integer.signum(gap.endX() - gap.startX());
    int alongZ = Integer.signum(gap.endZ() - gap.startZ());
    List<Gap> candidates =
        server.computeOnServer(
            minecraftServer -> {
              ServerLevel level = minecraftServer.overworld();
              List<Gap> found = new ArrayList<>();
              for (int shift : DIAGONAL_SHIFTS) {
                int x = gap.endX() - alongZ * shift;
                int z = gap.endZ() + alongX * shift;
                int y = surface(level, x, z);
                if (Math.abs(y - gap.endY()) <= DIAGONAL_MAX_HEIGHT_CHANGE) {
                  found.add(
                      new Gap(gap.startX(), gap.startY(), gap.startZ(), x, y, z, gap.score()));
                }
              }
              return found;
            });
    for (Gap candidate : candidates) {
      boolean walkable =
          context.computeOnClient(
              minecraft -> {
                PlanSession session = HangingBridgesClient.session();
                session.markStart(candidate.startX(), candidate.startY(), candidate.startZ());
                boolean valid =
                    session.markEnd(candidate.endX(), candidate.endY(), candidate.endZ())
                        == EndsCheck.VALID;
                session.clear();
                return valid;
              });
      if (walkable) {
        return candidate;
      }
    }
    throw new AssertionError("no diagonal end found along the far rim of " + gap);
  }

  private static void buildAndShoot(
      ClientGameTestContext context,
      TestServerContext server,
      Gap gap,
      BridgeType type,
      Consumer<PlanSession> reshape,
      String name) {
    List<BridgeBlocks.PlacedBlock> deck =
        context.computeOnClient(
            minecraft -> {
              PlanSession session = HangingBridgesClient.session();
              session.setMaterial(type == BridgeType.ARCH ? STONE_SLAB : WOOD_SLAB, true);
              session.markStart(gap.startX(), gap.startY(), gap.startZ());
              if (session.markEnd(gap.endX(), gap.endY(), gap.endZ()) != EndsCheck.VALID) {
                throw new AssertionError("mountain gap should plan a bridge: " + gap);
              }
              session.setType(type);
              reshape.accept(session);
              DeckPlan plan = session.plan();
              if (plan == null) {
                throw new AssertionError("no plan for " + gap);
              }
              List<BridgeBlocks.PlacedBlock> blocks = BridgeBlocks.of(session, plan).blocks();
              // The built bridge alone: no outlines over it.
              session.clear();
              return blocks;
            });
    List<BridgeBlocks.PlacedBlock> before =
        server.computeOnServer(
            minecraftServer -> {
              ServerLevel level = minecraftServer.overworld();
              List<BridgeBlocks.PlacedBlock> saved = new ArrayList<>(deck.size());
              for (BridgeBlocks.PlacedBlock block : deck) {
                saved.add(
                    new BridgeBlocks.PlacedBlock(block.pos(), level.getBlockState(block.pos())));
                level.setBlockAndUpdate(block.pos(), block.state());
              }
              return saved;
            });
    context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
    context.waitTicks(SETTLE_TICKS / 3);
    context.takeScreenshot(name);
    context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
    server.runOnServer(
        minecraftServer -> {
          ServerLevel level = minecraftServer.overworld();
          for (BridgeBlocks.PlacedBlock block : before) {
            level.setBlockAndUpdate(block.pos(), block.state());
          }
        });
  }

  private static String name(BridgeType type) {
    return type.name().toLowerCase(Locale.ROOT);
  }

  /**
   * The best gaps from the generator's noise heights (no chunk generated): two rims at least {@link
   * #MIN_RIM_HEIGHT} high, close in height, with a deep drop between them.
   */
  static List<Gap> findGaps(ServerLevel level) {
    ChunkGenerator generator = level.getChunkSource().getGenerator();
    RandomState random = level.getChunkSource().randomState();
    int cells = 2 * SEARCH_RADIUS / GRID_STEP + 1;
    int[][] heights = new int[cells][cells];
    for (int i = 0; i < cells; i++) {
      for (int j = 0; j < cells; j++) {
        heights[i][j] =
            generator.getFirstFreeHeight(
                    toBlock(i), toBlock(j), Heightmap.Types.OCEAN_FLOOR_WG, level, random)
                - 1;
      }
    }
    List<Gap> candidates = new ArrayList<>();
    for (int line = 0; line < cells; line++) {
      for (int along = 0; along < 2; along++) {
        boolean alongX = along == 0;
        for (int a = 1; a < cells - 1; a++) {
          int heightA = alongX ? heights[a][line] : heights[line][a];
          int nextA = alongX ? heights[a + 1][line] : heights[line][a + 1];
          if (heightA < MIN_RIM_HEIGHT || nextA > heightA - RIM_EDGE_DROP) {
            continue;
          }
          int highest = Integer.MIN_VALUE;
          int sum = 0;
          for (int b = a + 1; b < cells && (b - a) * GRID_STEP <= MAX_SPAN; b++) {
            int heightB = alongX ? heights[b][line] : heights[line][b];
            int beforeB = alongX ? heights[b - 1][line] : heights[line][b - 1];
            int span = (b - a) * GRID_STEP;
            if (span >= MIN_SPAN
                && heightB >= MIN_RIM_HEIGHT
                && beforeB <= heightB - RIM_EDGE_DROP
                && Math.abs(heightB - heightA) <= MAX_RIM_DIFFERENCE) {
              // Deep all the way across: on average, and with no ridge close to the rims.
              int rim = Math.min(heightA, heightB);
              int drop = rim - sum / (b - a - 1);
              if (drop >= MIN_DROP && highest <= rim - MIN_RIDGE_BELOW_RIM) {
                int score =
                    2 * drop + Math.min(span, BEST_SPAN) / 2 - 3 * Math.abs(heightB - heightA);
                candidates.add(
                    alongX
                        ? new Gap(
                            toBlock(a),
                            heightA,
                            toBlock(line),
                            toBlock(b),
                            heightB,
                            toBlock(line),
                            score)
                        : new Gap(
                            toBlock(line),
                            heightA,
                            toBlock(a),
                            toBlock(line),
                            heightB,
                            toBlock(b),
                            score));
              }
            }
            highest = Math.max(highest, heightB);
            sum += heightB;
          }
        }
      }
    }
    candidates.sort((first, second) -> Integer.compare(second.score(), first.score()));
    List<Gap> chosen = new ArrayList<>();
    for (Gap candidate : candidates) {
      boolean farFromChosen = true;
      for (Gap gap : chosen) {
        if (Math.abs(gap.middleX() - candidate.middleX())
                + Math.abs(gap.middleZ() - candidate.middleZ())
            < GAP_SEPARATION) {
          farFromChosen = false;
        }
      }
      if (farFromChosen) {
        chosen.add(candidate);
        if (chosen.size() == GAPS) {
          break;
        }
      }
    }
    return chosen;
  }

  private static int toBlock(int cell) {
    return cell * GRID_STEP - SEARCH_RADIUS;
  }

  /** The gap's ends on the generated surface (top block that blocks motion, leaves ignored). */
  static Gap onSurface(ServerLevel level, Gap gap) {
    return new Gap(
        gap.startX(),
        surface(level, gap.startX(), gap.startZ()),
        gap.startZ(),
        gap.endX(),
        surface(level, gap.endX(), gap.endZ()),
        gap.endZ(),
        gap.score());
  }

  private static int surface(ServerLevel level, int x, int z) {
    level.getChunk(x >> 4, z >> 4);
    return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
  }

  /**
   * A {@code tp} that sees the whole gap: tries several directions around the bridge's middle,
   * mostly from the side, and for each the lowest eye height whose line of sight to the middle
   * clears the terrain on the way (noise heights, plus a margin for trees); keeps the lowest.
   */
  static String cameraCommand(TestServerContext server, Gap gap) {
    return server.computeOnServer(
        minecraftServer -> {
          ServerLevel level = minecraftServer.overworld();
          ChunkGenerator generator = level.getChunkSource().getGenerator();
          RandomState random = level.getChunkSource().randomState();
          double alongX = Integer.signum(gap.endX() - gap.startX());
          double alongZ = Integer.signum(gap.endZ() - gap.startZ());
          double targetX = gap.middleX() + 0.5;
          double targetZ = gap.middleZ() + 0.5;
          double targetY = Math.min(gap.startY(), gap.endY()) - gap.span() * 0.1;
          double distance = Math.max(MIN_CAMERA_DISTANCE, gap.span() * CAMERA_DISTANCE_PER_SPAN);
          double bestX = 0;
          double bestZ = 0;
          double bestEye = Double.MAX_VALUE;
          for (int side = -1; side <= 1; side += 2) {
            for (double angle : CAMERA_ANGLES) {
              double radians = Math.toRadians(angle);
              // Across the bridge is (-alongZ, alongX); turn it by the angle towards the bridge.
              double acrossX = -alongZ * side;
              double acrossZ = alongX * side;
              double directionX = acrossX * Math.cos(radians) + alongX * Math.sin(radians);
              double directionZ = acrossZ * Math.cos(radians) + alongZ * Math.sin(radians);
              double x = targetX + directionX * distance;
              double z = targetZ + directionZ * distance;
              double eye = terrain(generator, random, level, x, z) + CAMERA_GROUND_CLEARANCE;
              for (int sample = 1; sample < SIGHT_SAMPLES; sample++) {
                double t = (double) sample / SIGHT_SAMPLES;
                if (t > SIGHT_IGNORED_NEAR_TARGET) {
                  break;
                }
                double ground =
                    terrain(generator, random, level, x + (targetX - x) * t, z + (targetZ - z) * t)
                        + SIGHT_CLEARANCE;
                // The line from the eye to the target passes above this ground.
                eye = Math.max(eye, (ground - targetY * t) / (1 - t));
              }
              eye = Math.max(eye, targetY + distance * MIN_CAMERA_RISE_PER_DISTANCE);
              if (eye < bestEye) {
                bestEye = eye;
                bestX = x;
                bestZ = z;
              }
            }
          }
          double dx = targetX - bestX;
          double dz = targetZ - bestZ;
          double dy = targetY - bestEye;
          float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
          float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
          return String.format(
              Locale.ROOT,
              "tp @p %.2f %.2f %.2f %.1f %.1f",
              bestX,
              bestEye - EYE_HEIGHT,
              bestZ,
              yaw,
              pitch);
        });
  }

  private static int terrain(
      ChunkGenerator generator, RandomState random, ServerLevel level, double x, double z) {
    return generator.getFirstFreeHeight(
        (int) Math.floor(x), (int) Math.floor(z), Heightmap.Types.WORLD_SURFACE_WG, level, random);
  }
}
