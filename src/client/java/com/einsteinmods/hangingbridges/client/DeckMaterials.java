package com.einsteinmods.hangingbridges.client;

import com.einsteinmods.hangingbridges.core.SlabPairing;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import org.jspecify.annotations.Nullable;

/**
 * Every slab in the game that pairs with a full block ({@link SlabPairing}), in registry order.
 * Built the first time the edit screen asks for it (one pass over the block registry, well under a
 * millisecond), never per frame; client thread only.
 */
public final class DeckMaterials {
  private static @Nullable List<DeckMaterial> all;

  private DeckMaterials() {}

  static List<DeckMaterial> all() {
    List<DeckMaterial> materials = all;
    if (materials == null) {
      materials = build();
      all = materials;
    }
    return materials;
  }

  /** The material for a slab id, or the first one when the id is unknown (a removed mod). */
  static DeckMaterial byIdOrFirst(String slabId) {
    List<DeckMaterial> materials = all();
    Identifier id = Identifier.tryParse(slabId);
    for (DeckMaterial material : materials) {
      if (material.slabId().equals(id)) {
        return material;
      }
    }
    return materials.getFirst();
  }

  /**
   * Slab ids of the game's {@link SlabBlock}s with no full block to pair, for client GameTests:
   * vanilla should only leave out the petrified oak slab.
   */
  public static List<String> unpairedSlabIds() {
    List<String> unpaired = new ArrayList<>();
    for (Block block : BuiltInRegistries.BLOCK) {
      if (block instanceof SlabBlock && pair(block).isEmpty()) {
        unpaired.add(BuiltInRegistries.BLOCK.getKey(block).toString());
      }
    }
    return unpaired;
  }

  /** The full block's id for each offered slab id, for client GameTests. */
  public static Map<String, String> fullBlockIdsBySlabId() {
    Map<String, String> ids = new LinkedHashMap<>();
    for (DeckMaterial material : all()) {
      ids.put(
          material.slabId().toString(),
          BuiltInRegistries.BLOCK.getKey(material.fullBlock()).toString());
    }
    return ids;
  }

  private static List<DeckMaterial> build() {
    List<DeckMaterial> materials = new ArrayList<>();
    for (Block block : BuiltInRegistries.BLOCK) {
      if (block instanceof SlabBlock) {
        pair(block).ifPresent(materials::add);
      }
    }
    return List.copyOf(materials);
  }

  private static Optional<DeckMaterial> pair(Block slab) {
    Identifier slabId = BuiltInRegistries.BLOCK.getKey(slab);
    String namespace = slabId.getNamespace();
    Predicate<String> exists =
        path ->
            BuiltInRegistries.BLOCK.containsKey(Identifier.fromNamespaceAndPath(namespace, path));
    @Nullable Block stairs =
        SlabPairing.stairsFor(slabId.getPath(), exists)
            .map(path -> blockAt(namespace, path))
            .filter(block -> block instanceof StairBlock)
            .orElse(null);
    return SlabPairing.fullBlockFor(slabId.getPath(), exists)
        .map(path -> new DeckMaterial(slabId, slab, blockAt(namespace, path), stairs));
  }

  private static Block blockAt(String namespace, String path) {
    return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(namespace, path));
  }
}
