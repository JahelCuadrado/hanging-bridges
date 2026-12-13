package com.einsteinmods.hangingbridges.client;

import java.util.Locale;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * What the deck is built from: a slab and the full block it is cut from. No item stacks here: they
 * need the item components a world binds, while this list can be made before one. Made once per
 * game, when the list is first built ({@link DeckMaterials}).
 */
record DeckMaterial(Identifier slabId, Block slab, Block fullBlock) {

  /** The slab with its type set: the lower or upper half of its block. */
  BlockState slabState(SlabType type) {
    return slab.defaultBlockState().setValue(SlabBlock.TYPE, type);
  }

  BlockState fullBlockState() {
    return fullBlock.defaultBlockState();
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
