package com.einsteinmods.hangingbridges.client;

import com.einsteinmods.hangingbridges.core.DeckPlan;
import com.einsteinmods.hangingbridges.core.DeckWidth;
import com.einsteinmods.hangingbridges.core.PieceKind;
import com.einsteinmods.hangingbridges.core.PlanSession;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Draws the ghost plan: an outline for each marked end and for every deck piece, coloured by what
 * to place there.
 *
 * <p>Submitted like vanilla's block outline ({@code LevelRenderer#submitBlockOutline}): the pose is
 * moved to the first end relative to the camera and the lines are written through {@link
 * SubmitNodeCollector#submitCustomGeometry} with {@link RenderTypes#linesTranslucent()}, or its
 * variant without depth write under improved transparency. Every row of the deck follows the same
 * curve, so each column is one box as wide as the deck: the box count does not grow with the width.
 * An arch bridge adds one box per column for the fill between the arch and the deck; stairs are two
 * boxes, the lower half and the raised back. Cost: with no end marked, one boolean read per frame;
 * with a plan, at most 129 boxes of 12 lines (256 for an arch or a deck of stairs) from cached
 * arrays, no allocation by this class (the two scratch vectors are reused; vanilla copies the pose
 * once per submit).
 */
final class PlanRenderer
    implements LevelRenderEvents.CollectSubmits, SubmitNodeCollector.CustomGeometryRenderer {
  private static final int END_COLOR = 0xE055FF55;
  private static final int SLAB_COLOR = 0xE0FFFFFF;
  private static final int FULL_BLOCK_COLOR = 0xE0FFD24D;
  private static final int FILL_COLOR = 0xE07FB2FF;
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
  public void collectSubmits(LevelSubmitContext context) {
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
    // Vanilla's own choice: with improved transparency on, drawing linesTranslucent() throws.
    RenderType lines =
        context.gameRenderer().useImprovedTransparency()
            ? RenderTypes.linesTranslucentNoDepthWrite()
            : RenderTypes.linesTranslucent();
    context.submitNodeCollector().submitCustomGeometry(poseStack, lines, this);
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
    // first row to its last, plus the rows a diagonal drifts across in that column.
    DeckWidth width = session.width();
    int previousShift = 0;
    for (int column = 0; column < plan.columnCount(); column++) {
      int distance = column + 1;
      int shift = session.sideShift(distance);
      int firstRow = Math.min(previousShift, shift) + width.firstRow();
      int lastRow = Math.max(previousShift, shift) + width.lastRow();
      previousShift = shift;
      int firstRowX = -stepZ * firstRow;
      int firstRowZ = stepX * firstRow;
      int lastRowX = -stepZ * lastRow;
      int lastRowZ = stepX * lastRow;
      PieceKind piece = plan.piece(column);
      float surface = 1.0F + plan.surfaceHalfHeight(column) / HALF_BLOCKS_PER_BLOCK;
      boolean stairs = piece.isStairs();
      float thickness = piece == PieceKind.FULL_BLOCK || stairs ? BLOCK_THICKNESS : SLAB_THICKNESS;
      int color = piece == PieceKind.FULL_BLOCK ? FULL_BLOCK_COLOR : SLAB_COLOR;
      int alongX = stepX * distance;
      int alongZ = stepZ * distance;
      int minX = alongX + Math.min(firstRowX, lastRowX);
      int minZ = alongZ + Math.min(firstRowZ, lastRowZ);
      int maxX = alongX + Math.max(firstRowX, lastRowX);
      int maxZ = alongZ + Math.max(firstRowZ, lastRowZ);
      if (stairs) {
        // The lower step over the whole column, then the back: the half toward the side it
        // rises to, up to the surface.
        box(
            pose,
            buffer,
            minX,
            minZ,
            maxX,
            maxZ,
            surface - thickness,
            surface - SLAB_THICKNESS,
            color);
        int backward = piece == PieceKind.STAIRS_RISING_TO_END ? 1 : -1;
        float halfX = stepX * backward * SLAB_THICKNESS;
        float halfZ = stepZ * backward * SLAB_THICKNESS;
        boxEdges(
            pose,
            buffer,
            minX - OUTSET + Math.max(0.0F, halfX),
            maxX + 1 + OUTSET + Math.min(0.0F, halfX),
            surface - SLAB_THICKNESS - OUTSET,
            surface + OUTSET,
            minZ - OUTSET + Math.max(0.0F, halfZ),
            maxZ + 1 + OUTSET + Math.min(0.0F, halfZ),
            color);
      } else {
        box(pose, buffer, minX, minZ, maxX, maxZ, surface - thickness, surface, color);
      }
      if (plan.hasArch()) {
        box(
            pose,
            buffer,
            minX,
            minZ,
            maxX,
            maxZ,
            1.0F + plan.archBottomHalfHeight(column) / HALF_BLOCKS_PER_BLOCK,
            surface - thickness,
            FILL_COLOR);
      }
    }
    int span = plan.span();
    int endShift = session.sideShift(span);
    int endX = stepX * span - stepZ * endShift;
    int endZ = stepZ * span + stepX * endShift;
    box(
        pose,
        buffer,
        endX,
        endZ,
        endX,
        endZ,
        plan.heightDifference(),
        plan.heightDifference() + BLOCK_THICKNESS,
        END_COLOR);
    if (editing) {
      editingArrows(pose, buffer, plan, stepX, stepZ);
    }
  }

  /**
   * Four arrows at the bottom of the deck while editing: up and down for its depth, and both ways
   * along the bridge for its position. On an arch they cross under its crown instead, since there
   * they move the arch, not the deck.
   */
  private void editingArrows(
      PoseStack.Pose pose, VertexConsumer buffer, DeckPlan plan, int stepX, int stepZ) {
    int bottomColumn = plan.shape().bottomColumn();
    int bottomShift = session.sideShift(bottomColumn);
    float centerX = stepX * bottomColumn - stepZ * bottomShift + 0.5F;
    float centerZ = stepZ * bottomColumn + stepX * bottomShift + 0.5F;
    if (plan.hasArch()) {
      float crown = 1.0F + plan.archBottomHalfHeight(bottomColumn - 1) / HALF_BLOCKS_PER_BLOCK;
      float crossY = crown - 2.0F * ARROW_GAP - ARROW_LENGTH;
      arrow(
          pose, buffer, centerX, crossY + ARROW_GAP, centerZ, 0, 1, 0, ARROW_LENGTH, stepX, stepZ);
      arrow(
          pose, buffer, centerX, crossY - ARROW_GAP, centerZ, 0, -1, 0, ARROW_LENGTH, stepX, stepZ);
      sideArrows(pose, buffer, centerX, crossY, centerZ, stepX, stepZ);
      return;
    }
    float surface = 1.0F + plan.surfaceHalfHeight(bottomColumn - 1) / HALF_BLOCKS_PER_BLOCK;
    float middleY = surface - SLAB_THICKNESS / 2.0F;
    float near = ARROW_GAP + SLAB_THICKNESS / 2.0F;
    float far = near + ARROW_LENGTH;
    arrow(pose, buffer, centerX, middleY + near, centerZ, 0, 1, 0, far - near, stepX, stepZ);
    arrow(pose, buffer, centerX, middleY - near, centerZ, 0, -1, 0, far - near, stepX, stepZ);
    sideArrows(pose, buffer, centerX, surface + SIDE_ARROW_LIFT, centerZ, stepX, stepZ);
  }

  /** Two arrows at height {@code y}, both ways along the bridge from its column's middle. */
  private void sideArrows(
      PoseStack.Pose pose,
      VertexConsumer buffer,
      float centerX,
      float y,
      float centerZ,
      int stepX,
      int stepZ) {
    float sideNear = ARROW_GAP + 0.5F;
    for (int side = -1; side <= 1; side += 2) {
      arrow(
          pose,
          buffer,
          centerX + side * stepX * sideNear,
          y,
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
    boxEdges(
        pose,
        buffer,
        minX - OUTSET,
        maxX + 1 + OUTSET,
        bottom - OUTSET,
        top + OUTSET,
        minZ - OUTSET,
        maxZ + 1 + OUTSET,
        color);
  }

  /** The twelve edges of the box between the given corners. */
  private void boxEdges(
      PoseStack.Pose pose,
      VertexConsumer buffer,
      float x0,
      float x1,
      float y0,
      float y1,
      float z0,
      float z1,
      int color) {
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
