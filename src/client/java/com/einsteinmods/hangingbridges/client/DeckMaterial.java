package com.einsteinmods.hangingbridges.client;

import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.StairsShape;
import org.jspecify.annotations.Nullable;

/**
 * What the deck is built from: a slab, the full block it is cut from and, when the game has them,
 * stairs of the same material (null otherwise). No item stacks here: they need the item components
 * a world binds, while this list can be made before one. Made once per game, when the list is first
 * built ({@link DeckMaterials}).
 */
record DeckMaterial(Identifier slabId, Block slab, Block fullBlock, @Nullable Block stairs) {

  /** The slab with its type set: the lower or upper half of its block. */
  BlockState slabState(SlabType type) {
    return slab.defaultBlockState().setValue(SlabBlock.TYPE, type);
  }

  BlockState fullBlockState() {
    return fullBlock.defaultBlockState();
  }

  boolean hasStairs() {
    return stairs != null;
  }

  /**
   * Upright straight stairs whose back (the full-height half) faces {@code back}: walking that way
   * climbs them ({@code FACING} names the back's side, as {@code models/block/stairs.json} shows).
   * The full block stands in when the material has no stairs, which no planned deck asks for.
   */
  BlockState stairsState(Direction back) {
    Block block = stairs;
    if (block == null) {
      return fullBlockState();
    }
    return block
        .defaultBlockState()
        .setValue(StairBlock.FACING, back)
        .setValue(StairBlock.HALF, Half.BOTTOM)
        .setValue(StairBlock.SHAPE, StairsShape.STRAIGHT);
  }

  /**
   * Whether the search text (already lower case) appears in either name, in the game's language.
   */
  boolean matches(String lowerCaseQuery) {
    return lowerCaseQuery.isEmpty()
        || slab.getName().getString().toLowerCase(Locale.ROOT).contains(lowerCaseQuery)
        || fullBlock.getName().getString().toLowerCase(Locale.ROOT).contains(lowerCaseQuery);
  }
}
