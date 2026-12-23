package com.einsteinmods.hangingbridges.core;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * Finds the full block a slab is cut from, by id: the game keeps no link between them (in 26.4
 * {@code Blocks#registerSlab} only copies the base block's properties) and a client on a server
 * receives no recipes. Every vanilla slab but the petrified oak one follows one of four patterns
 * once {@code _slab} is dropped: wood takes {@code _planks} ({@code oak_slab}), most keep the stem
 * ({@code stone_slab}, {@code white_wool_slab}), bricks and tiles take an {@code s} ({@code
 * brick_slab}, {@code deepslate_tile_slab}) and two take {@code _block} ({@code quartz_slab},
 * {@code purpur_slab}). Planks go first because {@code bamboo} is itself a block. Modded slabs
 * named the same way pair too; the rest are left out.
 */
public final class SlabPairing {
  private static final String SLAB_SUFFIX = "_slab";
  private static final String STAIRS_SUFFIX = "_stairs";
  private static final String[] STEM_SUFFIXES = {"_planks", "", "s", "_block"};

  private SlabPairing() {}

  /**
   * The full block's path for a slab's path, in the slab's own namespace.
   *
   * @param slabPath the slab's id path, such as {@code oak_slab}
   * @param blockExists whether a block with that path exists in the slab's namespace
   * @return the full block's path, or empty when the id does not end in {@code _slab} or no
   *     candidate exists
   */
  public static Optional<String> fullBlockFor(String slabPath, Predicate<String> blockExists) {
    if (!slabPath.endsWith(SLAB_SUFFIX) || slabPath.length() == SLAB_SUFFIX.length()) {
      return Optional.empty();
    }
    String stem = slabPath.substring(0, slabPath.length() - SLAB_SUFFIX.length());
    for (String suffix : STEM_SUFFIXES) {
      String candidate = stem + suffix;
      if (blockExists.test(candidate)) {
        return Optional.of(candidate);
      }
    }
    return Optional.empty();
  }

  /**
   * The stairs' path for a slab's path: every vanilla slab with stairs of the same material names
   * them by swapping {@code _slab} for {@code _stairs} (26.4: all but the cut sandstone, cut red
   * sandstone, smooth stone and petrified oak slabs, which have none).
   *
   * @return the stairs' path, or empty when the id does not end in {@code _slab} or no such block
   *     exists
   */
  public static Optional<String> stairsFor(String slabPath, Predicate<String> blockExists) {
    if (!slabPath.endsWith(SLAB_SUFFIX) || slabPath.length() == SLAB_SUFFIX.length()) {
      return Optional.empty();
    }
    String candidate =
        slabPath.substring(0, slabPath.length() - SLAB_SUFFIX.length()) + STAIRS_SUFFIX;
    return blockExists.test(candidate) ? Optional.of(candidate) : Optional.empty();
  }
}
