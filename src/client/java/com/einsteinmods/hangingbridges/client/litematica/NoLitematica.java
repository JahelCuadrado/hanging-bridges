package com.einsteinmods.hangingbridges.client.litematica;

import com.einsteinmods.hangingbridges.client.BridgeBlocks;

/** The bridge without Litematica: nothing is available, so no button ever calls it. */
enum NoLitematica implements LitematicaBridge {
  INSTANCE;

  @Override
  public boolean available() {
    return false;
  }

  @Override
  public Outcome saveAndPlace(BridgeBlocks deck, String fileName, String author) {
    return Outcome.DISABLED;
  }
}
