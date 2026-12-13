package com.einsteinmods.hangingbridges.client.mixin;

import com.einsteinmods.hangingbridges.client.HangingBridgesClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps vanilla from using the bridge tool unless it is off: {@code Minecraft#startUseItem} runs on
 * every right-click and every few ticks while it is held; with the wooden shovel in hand it would
 * turn grass into paths. The tool reads the clicks itself ({@code BridgeTool#onStartTick}).
 */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
  @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
  private void hangingbridges$blockToolUse(CallbackInfo callback) {
    if (HangingBridgesClient.tool().blocksUse((Minecraft) (Object) this)) {
      callback.cancel();
    }
  }
}
