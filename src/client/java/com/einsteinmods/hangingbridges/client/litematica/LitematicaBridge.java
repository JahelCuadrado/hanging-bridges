package com.einsteinmods.hangingbridges.client.litematica;

import com.einsteinmods.hangingbridges.client.BridgeBlocks;
import net.fabricmc.loader.api.FabricLoader;

/**
 * What the mod asks of Litematica, with no Litematica type in sight: only {@link
 * LitematicaIntegration} touches its classes, and that class is loaded only when Fabric reports
 * Litematica installed ({@link #create}). Without it the mod gets {@link NoLitematica} and the edit
 * screen shows no Litematica button. Client thread only (Litematica's own state is not
 * thread-safe).
 */
public interface LitematicaBridge {
  /** Litematica's mod id in {@code fabric.mod.json}. */
  String MOD_ID = "litematica";

  /** Whether the button is shown: Litematica is installed and no call to it has failed for good. */
  boolean available();

  /**
   * Saves the deck as {@code fileName}.litematic in Litematica's schematics folder, loads it and
   * places it where the deck goes, enabled, rendered and selected.
   */
  Outcome saveAndPlace(BridgeBlocks deck, String fileName, String author);

  /** What a call to Litematica did. */
  enum Outcome {
    DONE,
    /** Litematica could not write or read the file, or failed inside: only this call failed. */
    FAILED,
    /**
     * A class or method the bridge calls is gone (Litematica's internals changed): the integration
     * is now off until the game restarts.
     */
    DISABLED
  }

  /**
   * The bridge for this game: the integration when Litematica is loaded, else the no-op (also when
   * the integration class cannot even load against the installed Litematica).
   */
  static LitematicaBridge create() {
    if (!FabricLoader.getInstance().isModLoaded(MOD_ID)) {
      return NoLitematica.INSTANCE;
    }
    try {
      return new LitematicaIntegration();
    } catch (LinkageError incompatible) {
      return NoLitematica.INSTANCE;
    }
  }
}
