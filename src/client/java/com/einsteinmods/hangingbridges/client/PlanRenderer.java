package com.einsteinmods.hangingbridges.client;

import com.einsteinmods.hangingbridges.core.DeckPlan;
import com.einsteinmods.hangingbridges.core.DeckWidth;
import com.einsteinmods.hangingbridges.core.PieceKind;
import com.einsteinmods.hangingbridges.core.PlanSession;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Draws the ghost plan: an outline for each marked end and for every deck piece, coloured by what
 * to place there.
 *
 * <p>Submitted like vanilla's block outline ({@code LevelRenderer#submitBlockOutline}): the pose is
 * moved to the first end relative to the camera and the lines are written through {@link
 * SubmitNodeCollector#submitCustomGeometry} with {@link RenderTypes#linesTranslucent()}. Every row
 * of the deck follows the same curve, so each column is one box as wide as the deck: the box count
 * does not grow with the width. Cost: with no end marked, one boolean read per frame; with a plan,
 * at most 129 boxes of 12 lines from cached arrays, no allocation by this class (the two scratch
 * vectors are reused; vanilla copies the pose once per submit).
 */
final class PlanRenderer
    implements LevelRenderEvents.CollectSubmits, SubmitNodeCollector.CustomGeometryRenderer {
  private static final int END_COLOR = 0xE055FF55;
  private static final int SLAB_COLOR = 0xE0FFFFFF;
  private static final int FULL_BLOCK_COLOR = 0xE0FFD24D;
  private static final int ARROW_COLOR = 0xFFFFE14D;

  /** Arrows start this far from the bottom piece and are this long, with heads this wide. */
  private static final float ARROW_GAP = 0.3F;

  private static final float ARROW_LENGTH = 1.5F;
  private static final float ARROW_HEAD = 0.35F;

  /** Left/right arrows float this far above the deck so the deck's outlines do not hide them. */
  private static final float SIDE_ARROW_LIFT = 0.6F;

  /** Outlines sit this far outside the block so they stay visible on placed pieces. */
  private static final float OUTSET = 0.004F;

  private static final float SLAB_THICKNESS = 0.5F;
  private static final float BLOCK_THICKNESS = 1.0F;
  private static final float HALF_BLOCKS_PER_BLOCK = 2.0F;

  private final PlanSession session;
  private final Vector3f scratchPosition = new Vector3f();
  private final Vector3f scratchNormal = new Vector3f();
  private float lineWidth;

  /** Whether the edit panel is open this frame: read in collectSubmits, used when drawing. */
  private boolean editing;

  PlanRenderer(PlanSession session) {
    this.session = session;
  }

  @Override
  public void collectSubmits(LevelRenderContext context) {
    if (!session.hasStart()) {
      return;
    }
    lineWidth = context.gameRenderer().gameRenderState().windowRenderState.appropriateLineWidth;
    editing = BridgeTool.isEditing(Minecraft.getInstance());
    Vec3 camera = context.levelState().cameraRenderState.pos;
    PoseStack poseStack = context.poseStack();
    poseStack.pushPose();
    poseStack.translate(
        session.startX() - camera.x, session.startY() - camera.y, session.startZ() - camera.z);
    context
        .submitNodeCollector()
        .submitCustomGeometry(poseStack, RenderTypes.linesTranslucent(), this);
    poseStack.popPose();
  }

  /** Writes the lines, in block coordinates relative to the start block. */
  @Override
  public void render(PoseStack.Pose pose, VertexConsumer buffer) {
    box(pose, buffer, 0, 0, 0, 0, 0.0F, BLOCK_THICKNESS, END_COLOR);
    DeckPlan plan = session.plan();
    if (plan == null) {
      return;
    }
    int stepX = session.stepX();
    int stepZ = session.stepZ();
    // Rows run sideways, to the right of start-to-end at (-stepZ, stepX): a column spans from its
    // first row to its last.
    DeckWidth width = session.width();
    int firstRowX = -stepZ * width.firstRow();
    int firstRowZ = stepX * width.firstRow();
    int lastRowX = -stepZ * width.lastRow();
    int lastRowZ = stepX * width.lastRow();
    for (int column = 0; column < plan.columnCount(); column++) {
      int distance = column + 1;
      PieceKind piece = plan.piece(column);
      float surface = 1.0F + plan.surfaceHalfHeight(column) / HALF_BLOCKS_PER_BLOCK;
      float thickness = piece == PieceKind.FULL_BLOCK ? BLOCK_THICKNESS : SLAB_THICKNESS;
      int color = piece == PieceKind.FULL_BLOCK ? FULL_BLOCK_COLOR : SLAB_COLOR;
      int alongX = stepX * distance;
      int alongZ = stepZ * distance;
      box(
          pose,
          buffer,
          alongX + Math.min(firstRowX, lastRowX),
          alongZ + Math.min(firstRowZ, lastRowZ),
          alongX + Math.max(firstRowX, lastRowX),
          alongZ + Math.max(firstRowZ, lastRowZ),
          surface - thickness,
          surface,
          color);
    }
    int span = plan.span();
    box(
        pose,
        buffer,
        stepX * span,
        stepZ * span,
        stepX * span,
        stepZ * span,
        plan.heightDifference(),
        plan.heightDifference() + BLOCK_THICKNESS,
        END_COLOR);
    if (editing) {
      editingArrows(pose, buffer, plan, stepX, stepZ);
    }
  }

  /**
   * Four arrows at the bottom of the deck while editing: up and down for its depth, and both ways
   * along the bridge for its position.
   */
  private void editingArrows(
      PoseStack.Pose pose, VertexConsumer buffer, DeckPlan plan, int stepX, int stepZ) {
    int bottomColumn = plan.shape().bottomColumn();
    float surface = 1.0F + plan.surfaceHalfHeight(bottomColumn - 1) / HALF_BLOCKS_PER_BLOCK;
    float centerX = stepX * bottomColumn + 0.5F;
    float centerZ = stepZ * bottomColumn + 0.5F;
    float middleY = surface - SLAB_THICKNESS / 2.0F;
    float near = ARROW_GAP + SLAB_THICKNESS / 2.0F;
    float far = near + ARROW_LENGTH;
    arrow(pose, buffer, centerX, middleY + near, centerZ, 0, 1, 0, far - near, stepX, stepZ);
    arrow(pose, buffer, centerX, middleY - near, centerZ, 0, -1, 0, far - near, stepX, stepZ);
    float sideNear = ARROW_GAP + 0.5F;
    for (int side = -1; side <= 1; side += 2) {
      arrow(
          pose,
          buffer,
          centerX + side * stepX * sideNear,
          surface + SIDE_ARROW_LIFT,
          centerZ + side * stepZ * sideNear,
          side * stepX,
          0,
          side * stepZ,
          ARROW_LENGTH,
          0,
          0);
    }
  }

  /**
   * An arrow from {@code (x, y, z)} along the unit direction, its head opening along {@code (headX,
   * 0, headZ)} or, when that is zero, vertically.
   */
  private void arrow(
      PoseStack.Pose pose,
      VertexConsumer buffer,
      float x,
      float y,
      float z,
      float directionX,
      float directionY,
      float directionZ,
      float length,
      float headX,
      float headZ) {
    float tipX = x + directionX * length;
    float tipY = y + directionY * length;
    float tipZ = z + directionZ * length;
    line(pose, buffer, x, y, z, tipX, tipY, tipZ, ARROW_COLOR);
    float openY = headX == 0 && headZ == 0 ? ARROW_HEAD : 0.0F;
    float openX = headX * ARROW_HEAD;
    float openZ = headZ * ARROW_HEAD;
    float backX = tipX - directionX * ARROW_HEAD;
    float backY = tipY - directionY * ARROW_HEAD;
    float backZ = tipZ - directionZ * ARROW_HEAD;
    line(pose, buffer, tipX, tipY, tipZ, backX + openX, backY + openY, backZ + openZ, ARROW_COLOR);
    line(pose, buffer, tipX, tipY, tipZ, backX - openX, backY - openY, backZ - openZ, ARROW_COLOR);
  }

  /** A box over the blocks from {@code (minX, minZ)} to {@code (maxX, maxZ)}, both included. */
  private void box(
      PoseStack.Pose pose,
      VertexConsumer buffer,
      int minX,
      int minZ,
      int maxX,
      int maxZ,
      float bottom,
      float top,
      int color) {
    float x0 = minX - OUTSET;
    float x1 = maxX + 1 + OUTSET;
    float y0 = bottom - OUTSET;
    float y1 = top + OUTSET;
    float z0 = minZ - OUTSET;
    float z1 = maxZ + 1 + OUTSET;
    // Four edges along X, four along Y, four along Z.
    line(pose, buffer, x0, y0, z0, x1, y0, z0, color);
    line(pose, buffer, x0, y1, z0, x1, y1, z0, color);
    line(pose, buffer, x0, y0, z1, x1, y0, z1, color);
    line(pose, buffer, x0, y1, z1, x1, y1, z1, color);
    line(pose, buffer, x0, y0, z0, x0, y1, z0, color);
    line(pose, buffer, x1, y0, z0, x1, y1, z0, color);
    line(pose, buffer, x0, y0, z1, x0, y1, z1, color);
    line(pose, buffer, x1, y0, z1, x1, y1, z1, color);
    line(pose, buffer, x0, y0, z0, x0, y0, z1, color);
    line(pose, buffer, x1, y0, z0, x1, y0, z1, color);
    line(pose, buffer, x0, y1, z0, x0, y1, z1, color);
    line(pose, buffer, x1, y1, z0, x1, y1, z1, color);
  }

  private void line(
      PoseStack.Pose pose,
      VertexConsumer buffer,
      float startX,
      float startY,
      float startZ,
      float endX,
      float endY,
      float endZ,
      int color) {
    float deltaX = endX - startX;
    float deltaY = endY - startY;
    float deltaZ = endZ - startZ;
    float inverseLength =
        1.0F / (float) Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ);
    pose.transformNormal(
        deltaX * inverseLength, deltaY * inverseLength, deltaZ * inverseLength, scratchNormal);
    vertex(pose, buffer, startX, startY, startZ, color);
    vertex(pose, buffer, endX, endY, endZ, color);
  }

  private void vertex(
      PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, int color) {
    pose.pose().transformPosition(x, y, z, scratchPosition);
    buffer
        .addVertex(scratchPosition.x(), scratchPosition.y(), scratchPosition.z())
        .setColor(color)
        .setNormal(scratchNormal.x(), scratchNormal.y(), scratchNormal.z())
        .setLineWidth(lineWidth);
  }
}
