package com.einsteinmods.hangingbridges.client.litematica;

import com.einsteinmods.hangingbridges.client.BridgeBlocks;
import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.data.SchematicHolder;
import fi.dy.masa.litematica.schematic.LitematicaSchematic;
import fi.dy.masa.litematica.schematic.container.LitematicaBlockStateContainer;
import fi.dy.masa.litematica.schematic.placement.SchematicPlacement;
import fi.dy.masa.litematica.schematic.placement.SchematicPlacementManager;
import fi.dy.masa.litematica.selection.AreaSelection;
import fi.dy.masa.litematica.selection.Box;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The bridge to Litematica 0.30.0 (MaLiLib 0.31.0): the only class of the mod that imports
 * Litematica types, created by {@link LitematicaBridge#create} only after Fabric reports Litematica
 * loaded.
 *
 * <p>The deck is made the way Litematica's own "Save schematic" makes an empty one ({@link
 * LitematicaSchematic#createEmptySchematic}): one sub-region box spanning the deck, the selection's
 * origin set to its lowest corner, so the region sits at (0, 0, 0) and a container cell is the
 * world position minus that corner. Each piece is set in the region's container, then the file is
 * written with {@link LitematicaSchematic#writeToFile(Path, String, boolean)} and read back as
 * Litematica's "Load schematic" button reads it ({@link LitematicaSchematic#createFromFile(Path,
 * String)}), added to the loaded schematics ({@link SchematicHolder#addSchematic}) and placed as
 * that button places it with "create placement on load" ({@link SchematicPlacement#createFor},
 * {@link SchematicPlacementManager#addSchematicPlacement}, {@link
 * SchematicPlacementManager#setSelectedSchematicPlacement}).
 *
 * <p>A {@link LinkageError} escaping Litematica (its internals changed) turns the integration off
 * until the game restarts ({@link Outcome#DISABLED}); a runtime exception fails only that call.
 * Either way: one warning line in the log, no stack trace, and the game never crashes from here.
 */
final class LitematicaIntegration implements LitematicaBridge {
  private static final Logger LOGGER = LoggerFactory.getLogger(LitematicaIntegration.class);
  private static final String REGION_NAME = "Bridge";

  private boolean disabled;

  @Override
  public boolean available() {
    return !disabled;
  }

  @Override
  public Outcome saveAndPlace(BridgeBlocks deck, String fileName, String author) {
    if (disabled) {
      return Outcome.DISABLED;
    }
    try {
      return write(deck, fileName, author) ? Outcome.DONE : Outcome.FAILED;
    } catch (LinkageError failure) {
      disabled = true;
      LOGGER.warn("Litematica integration turned off: {}", failure.toString());
      return Outcome.DISABLED;
    } catch (RuntimeException failure) {
      LOGGER.warn("Litematica could not save {}: {}", fileName, failure.toString());
      return Outcome.FAILED;
    }
  }

  private static boolean write(BridgeBlocks deck, String fileName, String author) {
    BlockPos min = deck.min();
    AreaSelection selection = new AreaSelection();
    selection.setName(fileName);
    selection.addSubRegionBox(new Box(min, deck.max(), REGION_NAME), false);
    selection.setExplicitOrigin(min);
    LitematicaSchematic schematic = LitematicaSchematic.createEmptySchematic(selection, author);
    if (schematic == null) {
      return false;
    }
    LitematicaBlockStateContainer container = schematic.getSubRegionContainer(REGION_NAME);
    if (container == null) {
      return false;
    }
    for (BridgeBlocks.PlacedBlock block : deck.blocks()) {
      BlockPos pos = block.pos();
      container.set(
          pos.getX() - min.getX(), pos.getY() - min.getY(), pos.getZ() - min.getZ(), block.state());
    }
    schematic.getMetadata().setTotalBlocks(deck.blocks().size());
    Path folder = DataManager.getSchematicsBaseDirectory();
    if (!schematic.writeToFile(folder, fileName, false)) {
      return false;
    }
    LitematicaSchematic saved = LitematicaSchematic.createFromFile(folder, fileName);
    if (saved == null) {
      return false;
    }
    SchematicHolder.getInstance().addSchematic(saved, false);
    SchematicPlacementManager manager = DataManager.getSchematicPlacementManager();
    SchematicPlacement placement = SchematicPlacement.createFor(saved, min, fileName, true, true);
    manager.addSchematicPlacement(placement, true);
    manager.setSelectedSchematicPlacement(placement);
    return true;
  }
}
