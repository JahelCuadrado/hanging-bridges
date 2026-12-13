package com.einsteinmods.hangingbridges.client;

import com.einsteinmods.hangingbridges.core.PlanSession;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/** An unbound key to clear the plan (the deck is reshaped from the edit panel's buttons). */
public final class HangingBridgesKeyMappings {
  private static final KeyMapping.Category CATEGORY =
      KeyMapping.Category.register(HangingBridgesClient.id("main"));

  private final PlanSession session;
  private final KeyMapping clearPlan = register("clear", InputConstants.UNKNOWN.getValue());

  HangingBridgesKeyMappings(PlanSession session) {
    this.session = session;
  }

  /** Per client tick: one click counter read; work only on a press. */
  void onClientTick(Minecraft minecraft) {
    while (clearPlan.consumeClick()) {
      session.clear();
      LocalPlayer player = minecraft.player;
      if (player != null) {
        player.sendOverlayMessage(
            Component.translatable("message." + HangingBridgesClient.MOD_ID + ".cleared"));
      }
    }
  }

  private static KeyMapping register(String name, int defaultKey) {
    return KeyMappingHelper.registerKeyMapping(
        new KeyMapping("key." + HangingBridgesClient.MOD_ID + "." + name, defaultKey, CATEGORY));
  }
}
