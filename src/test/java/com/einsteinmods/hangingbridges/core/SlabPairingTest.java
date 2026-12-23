package com.einsteinmods.hangingbridges.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SlabPairingTest {
  /** Every vanilla slab of 26.4 and its block, from the decompiled sources. */
  private static final Path VANILLA_SLABS = Path.of("src/test/resources/vanilla-slabs-26.4.txt");

  /** A vanilla block named like the stem of a slab cut from another block (bamboo_slab: planks). */
  private static final Set<String> MISLEADING_BLOCKS = Set.of("bamboo");

  @Test
  void everyVanillaSlabPairsWithItsBlock() throws IOException {
    Map<String, String> pairs = vanillaPairs();
    Set<String> blocks = new HashSet<>(pairs.values());
    blocks.addAll(MISLEADING_BLOCKS);
    for (Map.Entry<String, String> pair : pairs.entrySet()) {
      assertEquals(
          Optional.of(pair.getValue()),
          SlabPairing.fullBlockFor(pair.getKey(), blocks::contains),
          pair.getKey());
    }
    assertEquals(105, pairs.size(), "26.4 has 105 slabs besides the petrified oak one");
  }

  @Test
  void slabWithoutBlockIsLeftOut() {
    assertFalse(
        SlabPairing.fullBlockFor("petrified_oak_slab", Set.of("oak_planks")::contains).isPresent());
  }

  @Test
  void idNotEndingInSlabIsLeftOut() {
    assertFalse(SlabPairing.fullBlockFor("oak_stairs", Set.of("oak_planks")::contains).isPresent());
    assertFalse(SlabPairing.fullBlockFor("_slab", Set.of("", "s")::contains).isPresent());
  }

  @Test
  void woodPrefersPlanksOverABlockNamedLikeTheStem() {
    assertEquals(
        Optional.of("bamboo_planks"),
        SlabPairing.fullBlockFor("bamboo_slab", Set.of("bamboo", "bamboo_planks")::contains));
  }

  private static Map<String, String> vanillaPairs() throws IOException {
    Map<String, String> pairs = new LinkedHashMap<>();
    for (String line : Files.readAllLines(VANILLA_SLABS, StandardCharsets.UTF_8)) {
      if (line.isBlank() || line.startsWith("#")) {
        continue;
      }
      String[] parts = line.split(" ");
      pairs.put(parts[0], parts[1]);
    }
    return pairs;
  }

  @Test
  void stairsSwapTheSlabSuffix() {
    Set<String> blocks = Set.of("oak_stairs", "stone_brick_stairs");
    assertEquals(Optional.of("oak_stairs"), SlabPairing.stairsFor("oak_slab", blocks::contains));
    assertEquals(
        Optional.of("stone_brick_stairs"),
        SlabPairing.stairsFor("stone_brick_slab", blocks::contains));
    assertFalse(SlabPairing.stairsFor("smooth_stone_slab", blocks::contains).isPresent());
    assertFalse(SlabPairing.stairsFor("oak_stairs", blocks::contains).isPresent());
  }
}
