package com.einsteinmods.hangingbridges.client;

import com.einsteinmods.hangingbridges.client.litematica.LitematicaBridge;
import com.einsteinmods.hangingbridges.core.PlanSession;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.resources.Identifier;

/** Client entrypoint: the bridge tool, its key, its HUD label and the ghost plan renderer. */
public final class HangingBridgesClient implements ClientModInitializer {
  public static final String MOD_ID = "hangingbridges";

  /** The bridge being planned; client-thread only. */
  private static final PlanSession SESSION = new PlanSession();

  private static final BridgeTool TOOL = new BridgeTool(SESSION, LitematicaBridge.create());

  public static Identifier id(String path) {
    return Identifier.fromNamespaceAndPath(MOD_ID, path);
  }

  /** The bridge being planned, for client GameTests; read and change it on the client thread. */
  public static PlanSession session() {
    return SESSION;
  }

  /** The bridge tool, for the input mixins; client thread only. */
  public static BridgeTool tool() {
    return TOOL;
  }

  @Override
  public void onInitializeClient() {
    HangingBridgesKeyMappings keys = new HangingBridgesKeyMappings(SESSION);
    ClientTickEvents.START_CLIENT_TICK.register(TOOL::onStartTick);
    ClientTickEvents.END_CLIENT_TICK.register(keys::onClientTick);
    LevelRenderEvents.COLLECT_SUBMITS.register(new PlanRenderer(SESSION));
    HudElementRegistry.addLast(id("tool_mode"), new ToolModeLabel(TOOL));
    // A plan belongs to one world: leaving it forgets the plan.
    ClientPlayConnectionEvents.DISCONNECT.register((listener, minecraft) -> SESSION.clear());
  }
}
