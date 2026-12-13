package com.einsteinmods.hangingbridges.client.mixin;

import com.einsteinmods.hangingbridges.client.HangingBridgesClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Ctrl + scroll with the bridge tool changes its mode instead of the hotbar slot ({@code
 * MouseHandler#onScroll} otherwise selects the next slot). Cost per scroll event: one main-hand
 * item check, only while Ctrl is held.
 */
@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
  @Shadow @Final private Minecraft minecraft;

  @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
  private void hangingbridges$cycleToolMode(
      long handle, double xOffset, double yOffset, CallbackInfo callback) {
    if (handle == minecraft.getWindow().handle()
        && HangingBridgesClient.tool().onScroll(minecraft, yOffset)) {
      callback.cancel();
    }
  }
}
