package com.einsteinmods.hangingbridges.client;

import com.einsteinmods.hangingbridges.core.BridgeType;
import com.einsteinmods.hangingbridges.core.DeckPlanner;
import com.einsteinmods.hangingbridges.core.EndsCheck;
import com.einsteinmods.hangingbridges.core.PlanSession;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.lang.management.ManagementFactory;

/**
 * Dev-only timing of {@link PlanRenderer#render} on the largest plan (a {@link EndsCheck#MAX_SPAN}
 * block bridge) of a given type and deck width, writing into a vertex sink that discards
 * everything: the mod's own per-frame cost, without vanilla's buffer upload. Also counts the bytes
 * allocated on this thread while drawing.
 */
public final class PlanRendererTiming {
  private static final int WARM_UP_FRAMES = 20_000;
  private static final int MEASURED_FRAMES = 20_000;

  private PlanRendererTiming() {}

  /** Nanoseconds and bytes allocated per frame, averaged over the measured frames. */
  public record Result(double nanosPerFrame, double bytesPerFrame, int verticesPerFrame) {}

  public static Result measureLargestPlan(int deckWidth, BridgeType type) {
    PlanSession session = new PlanSession();
    session.setType(type);
    session.widenRight(deckWidth - 1);
    session.markStart(0, 64, 0);
    session.markEnd(EndsCheck.MAX_SPAN, 64 - EndsCheck.MAX_HEIGHT_DIFFERENCE / 2, 0);
    session.adjustDepth(DeckPlanner.MAX_DEPTH_HALF_BLOCKS);
    PlanRenderer renderer = new PlanRenderer(session);
    PoseStack.Pose pose = new PoseStack().last();
    CountingSink sink = new CountingSink();

    for (int frame = 0; frame < WARM_UP_FRAMES; frame++) {
      renderer.render(pose, sink);
    }
    com.sun.management.ThreadMXBean threads =
        (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    sink.vertices = 0;
    long bytesBefore = threads.getCurrentThreadAllocatedBytes();
    long start = System.nanoTime();
    for (int frame = 0; frame < MEASURED_FRAMES; frame++) {
      renderer.render(pose, sink);
    }
    long elapsed = System.nanoTime() - start;
    long bytes = threads.getCurrentThreadAllocatedBytes() - bytesBefore;
    return new Result(
        (double) elapsed / MEASURED_FRAMES,
        (double) bytes / MEASURED_FRAMES,
        (int) (sink.vertices / MEASURED_FRAMES));
  }

  /** Accepts vertices and keeps only a count, so the JIT cannot drop the work. */
  private static final class CountingSink implements VertexConsumer {
    private long vertices;

    @Override
    public VertexConsumer addVertex(float x, float y, float z) {
      vertices++;
      return this;
    }

    @Override
    public VertexConsumer setColor(int r, int g, int b, int a) {
      return this;
    }

    @Override
    public VertexConsumer setColor(int color) {
      return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v) {
      return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v) {
      return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v) {
      return this;
    }

    @Override
    public VertexConsumer setUv3(float u, float v) {
      return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z) {
      return this;
    }

    @Override
    public VertexConsumer setLineWidth(float width) {
      return this;
    }
  }
}
