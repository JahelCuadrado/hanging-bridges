package com.einsteinmods.hangingbridges.client;

import com.einsteinmods.hangingbridges.core.DeckPlan;
import com.einsteinmods.hangingbridges.core.DeckWidth;
import com.einsteinmods.hangingbridges.core.PlanSession;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * The deck as world blocks: every piece of every row (and, for an arch, the fill under it), between
 * the two ends (the marked blocks themselves are the banks and are not part of it), with the box
 * that encloses them. Built on a button press, never per frame.
 *
 * @param min lowest corner of the enclosing box
 * @param max highest corner of the enclosing box
 * @param blocks each piece with its world position
 */
public record BridgeBlocks(BlockPos min, BlockPos max, List<PlacedBlock> blocks) {
  /** One deck piece in the world. */
  public record PlacedBlock(BlockPos pos, BlockState state) {}

  public BridgeBlocks {
    blocks = List.copyOf(blocks);
  }

  /** The deck of the session's plan in the session's material, as wide as the session's width. */
  public static BridgeBlocks of(PlanSession session, DeckPlan plan) {
    return of(session, plan, DeckMaterials.byIdOrFirst(session.materialSlabId()));
  }

  private static BridgeBlocks of(PlanSession session, DeckPlan plan, DeckMaterial material) {
    BlockState bottomSlab = material.slabState(SlabType.BOTTOM);
    BlockState topSlab = material.slabState(SlabType.TOP);
    BlockState fullBlock = material.fullBlockState();
    Direction towardEnd =
        Direction.getNearest(session.stepX(), 0, session.stepZ(), Direction.NORTH);
    BlockState stairsRisingToEnd = material.stairsState(towardEnd);
    BlockState stairsRisingToStart = material.stairsState(towardEnd.getOpposite());
    DeckWidth width = session.width();
    int stepX = session.stepX();
    int stepZ = session.stepZ();
    // Looking from the start to the end, the right-hand side is (-stepZ, stepX).
    int rightX = -stepZ;
    int rightZ = stepX;
    List<PlacedBlock> blocks = new ArrayList<>();
    int minX = Integer.MAX_VALUE;
    int minY = Integer.MAX_VALUE;
    int minZ = Integer.MAX_VALUE;
    int maxX = Integer.MIN_VALUE;
    int maxY = Integer.MIN_VALUE;
    int maxZ = Integer.MIN_VALUE;
    int previousShift = 0;
    for (int column = 0; column < plan.columnCount(); column++) {
      int distance = column + 1;
      // A diagonal deck drifts sideways: the column also covers the rows it drifts across.
      int shift = session.sideShift(distance);
      int firstRow = Math.min(previousShift, shift) + width.firstRow();
      int lastRow = Math.max(previousShift, shift) + width.lastRow();
      previousShift = shift;
      int y = session.startY() + plan.pieceBlockY(column);
      BlockState state =
          switch (plan.piece(column)) {
            case BOTTOM_SLAB -> bottomSlab;
            case TOP_SLAB -> topSlab;
            case FULL_BLOCK -> fullBlock;
            case STAIRS_RISING_TO_END -> stairsRisingToEnd;
            case STAIRS_RISING_TO_START -> stairsRisingToStart;
          };
      // The fill runs from the arch's underside (a half-block one starts with a top slab) up to
      // the block under the piece.
      int fillBottomY = y;
      boolean fillStartsWithSlab = false;
      if (plan.hasArch()) {
        int archBottom = plan.archBottomHalfHeight(column);
        fillBottomY = session.startY() + 1 + Math.floorDiv(archBottom, 2);
        fillStartsWithSlab = Math.floorMod(archBottom, 2) != 0;
      }
      for (int row = firstRow; row <= lastRow; row++) {
        int x = session.startX() + stepX * distance + rightX * row;
        int z = session.startZ() + stepZ * distance + rightZ * row;
        blocks.add(new PlacedBlock(new BlockPos(x, y, z), state));
        for (int fillY = fillBottomY; fillY < y; fillY++) {
          BlockState fill = fillStartsWithSlab && fillY == fillBottomY ? topSlab : fullBlock;
          blocks.add(new PlacedBlock(new BlockPos(x, fillY, z), fill));
        }
        minX = Math.min(minX, x);
        minY = Math.min(minY, Math.min(y, fillBottomY));
        minZ = Math.min(minZ, z);
        maxX = Math.max(maxX, x);
        maxY = Math.max(maxY, y);
        maxZ = Math.max(maxZ, z);
      }
    }
    return new BridgeBlocks(new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ), blocks);
  }
}
