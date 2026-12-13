package com.einsteinmods.hangingbridges.client;

import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Bottom-left label naming the tool's mode and what a right-click does, shown only while the tool
 * is in hand and not {@link ToolMode#OFF}. Its lines wrap to the gap left of the hotbar and its
 * left-hand offhand slot (vanilla {@code Hud}: hotbar at {@code center - 91}, offhand 29 wider), so
 * they never cover them. Per frame otherwise: one field read and at most one main-hand item check;
 * while shown, a few int compares: the wrapped lines are rebuilt only when the mode, GUI width or
 * language changes.
 */
final class ToolModeLabel implements HudElement {
  private static final int MARGIN = 4;
  private static final int LINE_HEIGHT = 10;
  private static final int TITLE_COLOR = 0xFFFFD24D;
  private static final int HINT_COLOR = 0xFFE0E0E0;
  private static final String PREFIX = "hud." + HangingBridgesClient.MOD_ID + ".";

  /** Half the vanilla hotbar width plus its left offhand slot ({@code Hud#extractItemHotbar}). */
  private static final int HOTBAR_HALF_WIDTH_WITH_OFFHAND = 91 + 29;

  /** Narrowest wrap width, so a tiny window still shows a few words per line. */
  private static final int MIN_WRAP_WIDTH = 60;

  private final BridgeTool tool;
  private final Component[] titles = new Component[ToolMode.values().length];
  private final Component[] hints = new Component[ToolMode.values().length];
  private final Component scrollHint = Component.translatable(PREFIX + "scroll");

  private ToolMode cachedMode;
  private int cachedGuiWidth = -1;
  private String cachedLanguage;
  private List<FormattedCharSequence> titleLines = List.of();
  private List<FormattedCharSequence> hintLines = List.of();
  private List<FormattedCharSequence> scrollLines = List.of();

  ToolModeLabel(BridgeTool tool) {
    this.tool = tool;
    for (ToolMode mode : ToolMode.values()) {
      if (mode == ToolMode.OFF) {
        continue;
      }
      String key = mode.name().toLowerCase(Locale.ROOT);
      titles[mode.ordinal()] = Component.translatable(PREFIX + "mode." + key);
      hints[mode.ordinal()] = Component.translatable(PREFIX + "hint." + key);
    }
  }

  @Override
  public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
    ToolMode current = tool.mode();
    if (current == ToolMode.OFF) {
      return;
    }
    Minecraft minecraft = Minecraft.getInstance();
    if (!BridgeTool.isHeld(minecraft.player)) {
      return;
    }
    int guiWidth = graphics.guiWidth();
    String language = minecraft.getLanguageManager().getSelected();
    if (current != cachedMode || guiWidth != cachedGuiWidth || !language.equals(cachedLanguage)) {
      wrap(minecraft.font, current, guiWidth);
      cachedMode = current;
      cachedGuiWidth = guiWidth;
      cachedLanguage = language;
    }
    int lineCount = titleLines.size() + hintLines.size() + scrollLines.size();
    int y = graphics.guiHeight() - MARGIN - lineCount * LINE_HEIGHT;
    y = drawLines(graphics, minecraft.font, titleLines, y, TITLE_COLOR);
    y = drawLines(graphics, minecraft.font, hintLines, y, HINT_COLOR);
    drawLines(graphics, minecraft.font, scrollLines, y, HINT_COLOR);
  }

  private void wrap(Font font, ToolMode mode, int guiWidth) {
    int width =
        Math.max(MIN_WRAP_WIDTH, guiWidth / 2 - HOTBAR_HALF_WIDTH_WITH_OFFHAND - 2 * MARGIN);
    titleLines = font.split(titles[mode.ordinal()], width);
    hintLines = font.split(hints[mode.ordinal()], width);
    scrollLines = font.split(scrollHint, width);
  }

  private static int drawLines(
      GuiGraphicsExtractor graphics,
      Font font,
      List<FormattedCharSequence> lines,
      int y,
      int color) {
    int lineY = y;
    for (int index = 0; index < lines.size(); index++) {
      graphics.text(font, lines.get(index), MARGIN, lineY, color);
      lineY += LINE_HEIGHT;
    }
    return lineY;
  }
}
