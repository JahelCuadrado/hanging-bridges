package com.einsteinmods.hangingbridges.client;

import com.einsteinmods.hangingbridges.client.litematica.LitematicaBridge;
import com.einsteinmods.hangingbridges.core.BridgeType;
import com.einsteinmods.hangingbridges.core.DeckPlan;
import com.einsteinmods.hangingbridges.core.DeckWidth;
import com.einsteinmods.hangingbridges.core.PlanSession;
import com.einsteinmods.hangingbridges.core.Reshape;
import com.mojang.blaze3d.platform.InputConstants;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The bridge's edit panel, opened by a right-click in modify mode: four arrows reshape the deck, on
 * an arch − / + curve its deck up, − / + add or remove rows on its left and on its right, a
 * searchable list picks its block, one button forgets the bridge and, with Litematica installed,
 * one button saves it and places it there.
 *
 * <p>It neither pauses the game nor darkens or blurs the world ({@link #extractBackground} draws
 * only the panel's backdrop, instead of {@code Screen#extractBackground}'s blur and menu texture),
 * so the ghost plan stays in view and follows each click. The arrow keys press the arrows unless
 * the search box has focus; a right-click outside the panel, Escape or "Done" closes it.
 *
 * <p>Cost: nothing while closed. Open, vanilla widgets plus one translucent fill per frame; texts
 * are built when something changes, not per frame.
 */
final class BridgeEditScreen extends Screen {
  private static final String PREFIX = "screen." + HangingBridgesClient.MOD_ID + ".";
  private static final String MESSAGE_PREFIX = "message." + HangingBridgesClient.MOD_ID + ".";

  private static final int PANEL_WIDTH = 180;
  private static final int MARGIN = 6;
  private static final int PADDING = 4;
  private static final int BUTTON_SIZE = 20;
  private static final int GAP = 2;
  private static final int ROW_HEIGHT = 20;
  private static final int ICON_SIZE = 16;
  private static final int TEXT_COLOR = 0xFFFFFFFF;
  private static final int PANEL_COLOR = 0xA0101010;

  /** On a short screen the list may shrink to one row (it scrolls) so no button hides under it. */
  private static final int LIST_HEIGHT_MIN = ROW_HEIGHT;

  /** One click moves the bottom half a block up or down, or one block along the bridge. */
  private static final int DEPTH_STEP_HALF_BLOCKS = 1;

  private static final int ONE_BLOCK = 1;
  private static final int SCREEN_LEFT = -1;
  private static final int SCREEN_RIGHT = 1;
  private static final DateTimeFormatter FILE_TIME =
      DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss", Locale.ROOT);
  private static final String FILE_PREFIX = "hanging-bridge-";

  private final PlanSession session;
  private final BridgeTool tool;
  private final LitematicaBridge litematica;
  private @Nullable EditBox search;
  private @Nullable MaterialList materials;
  private @Nullable Button saveToLitematica;
  private @Nullable Button raise;
  private @Nullable Button lower;
  private Component leftRowsLabel = Component.empty();
  private Component rightRowsLabel = Component.empty();
  private Component curveLabel = Component.empty();
  private String query = "";
  private int panelLeft;
  private int leftRowsLabelY;
  private int rightRowsLabelY;
  private int curveLabelY;

  BridgeEditScreen(PlanSession session, BridgeTool tool, LitematicaBridge litematica) {
    super(Component.translatable(PREFIX + "title"));
    this.session = session;
    this.tool = tool;
    this.litematica = litematica;
  }

  @Override
  protected void init() {
    panelLeft = width - PANEL_WIDTH - MARGIN;
    int left = panelLeft + PADDING;
    int inner = PANEL_WIDTH - 2 * PADDING;
    int y = MARGIN + PADDING;

    int step = BUTTON_SIZE + GAP;
    addRenderableWidget(
        Button.builder(typeLabel(), this::nextType)
            .bounds(left, y, inner, BUTTON_SIZE)
            .tooltip(Tooltip.create(Component.translatable(PREFIX + "type.tooltip")))
            .build());
    y += step + GAP;

    int arrowX = left + (inner - BUTTON_SIZE) / 2;
    raise = arrow("up", arrowX, y, () -> reshape(-DEPTH_STEP_HALF_BLOCKS, 0));
    arrow("left", arrowX - step, y + step, () -> reshape(0, -ONE_BLOCK));
    arrow("right", arrowX + step, y + step, () -> reshape(0, ONE_BLOCK));
    lower = arrow("down", arrowX, y + 2 * step, () -> reshape(DEPTH_STEP_HALF_BLOCKS, 0));
    updateDepthTooltips();
    y += 3 * step + GAP;

    boolean arch = session.type() == BridgeType.ARCH;
    if (arch) {
      curveLabelY = curveButtons(left, inner, y);
      y += step;
    }

    leftRowsLabelY = rowButtons("left", left, inner, y, SCREEN_LEFT);
    y += step;
    rightRowsLabelY = rowButtons("right", left, inner, y, SCREEN_RIGHT);
    y += step + GAP;

    EditBox searchBox =
        new EditBox(font, left, y, inner, BUTTON_SIZE, Component.translatable(PREFIX + "search"));
    searchBox.setHint(Component.translatable(PREFIX + "search"));
    searchBox.setValue(query);
    searchBox.setResponder(this::filter);
    search = addRenderableWidget(searchBox);
    y += step + GAP;

    int bottom = height - MARGIN - PADDING;
    // "Remove bridge" and "Done" share the last row, so the block list keeps its room.
    int half = (inner - GAP) / 2;
    addRenderableWidget(
        Button.builder(Component.translatable(PREFIX + "remove"), button -> removeBridge())
            .bounds(left, bottom - BUTTON_SIZE, half, BUTTON_SIZE)
            .tooltip(Tooltip.create(Component.translatable(PREFIX + "remove.tooltip")))
            .build());
    addRenderableWidget(
        Button.builder(Component.translatable(PREFIX + "done"), button -> onClose())
            .bounds(left + inner - half, bottom - BUTTON_SIZE, half, BUTTON_SIZE)
            .build());
    bottom -= step;
    if (litematica.available()) {
      saveToLitematica =
          addRenderableWidget(
              Button.builder(
                      Component.translatable(PREFIX + "litematica"), button -> saveToLitematica())
                  .bounds(left, bottom - BUTTON_SIZE, inner, BUTTON_SIZE)
                  .tooltip(Tooltip.create(Component.translatable(PREFIX + "litematica.tooltip")))
                  .build());
      bottom -= step;
    }

    int listHeight = Math.max(LIST_HEIGHT_MIN, bottom - GAP - y);
    MaterialList list = new MaterialList(minecraft, inner, listHeight, y);
    list.setX(left);
    materials = addRenderableWidget(list);
    filter(searchBox.getValue());
    refreshWidth();
  }

  @Override
  public boolean isPauseScreen() {
    return false;
  }

  /** Only a translucent backdrop behind the panel: no blur, no darkening of the world. */
  @Override
  public void extractBackground(
      GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
    graphics.fill(panelLeft, MARGIN, panelLeft + PANEL_WIDTH, height - MARGIN, PANEL_COLOR);
  }

  @Override
  public void extractRenderState(
      GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
    super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    int labelX = panelLeft + PANEL_WIDTH / 2;
    graphics.centeredText(font, leftRowsLabel, labelX, leftRowsLabelY, TEXT_COLOR);
    graphics.centeredText(font, rightRowsLabel, labelX, rightRowsLabelY, TEXT_COLOR);
    if (session.type() == BridgeType.ARCH) {
      graphics.centeredText(font, curveLabel, labelX, curveLabelY, TEXT_COLOR);
    }
  }

  @Override
  public boolean keyPressed(KeyEvent event) {
    EditBox searchBox = search;
    if (searchBox == null || !searchBox.isFocused()) {
      switch (event.key()) {
        case InputConstants.KEY_UP -> {
          reshape(-DEPTH_STEP_HALF_BLOCKS, 0);
          return true;
        }
        case InputConstants.KEY_DOWN -> {
          reshape(DEPTH_STEP_HALF_BLOCKS, 0);
          return true;
        }
        case InputConstants.KEY_LEFT -> {
          reshape(0, -ONE_BLOCK);
          return true;
        }
        case InputConstants.KEY_RIGHT -> {
          reshape(0, ONE_BLOCK);
          return true;
        }
        default -> {
          // Any other key goes to the widgets below.
        }
      }
    }
    return super.keyPressed(event);
  }

  /** A right-click outside the widgets closes the panel, as a right-click opened it. */
  @Override
  public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
    if (super.mouseClicked(event, doubleClick)) {
      return true;
    }
    if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
      onClose();
      return true;
    }
    return false;
  }

  private Button arrow(String name, int x, int y, Runnable action) {
    return addRenderableWidget(
        Button.builder(Component.translatable(PREFIX + "arrow." + name), button -> action.run())
            .bounds(x, y, BUTTON_SIZE, BUTTON_SIZE)
            .tooltip(Tooltip.create(Component.translatable(PREFIX + "arrow." + name + ".tooltip")))
            .build());
  }

  /** On an arch ↑ and ↓ move only the arch's feet, not the deck: their help says so. */
  private void updateDepthTooltips() {
    String suffix = session.type() == BridgeType.ARCH ? ".tooltip.arch" : ".tooltip";
    if (raise != null) {
      raise.setTooltip(Tooltip.create(Component.translatable(PREFIX + "arrow.up" + suffix)));
    }
    if (lower != null) {
      lower.setTooltip(Tooltip.create(Component.translatable(PREFIX + "arrow.down" + suffix)));
    }
  }

  private Component typeLabel() {
    return Component.translatable(
        PREFIX + "type",
        Component.translatable(PREFIX + "type." + session.type().name().toLowerCase(Locale.ROOT)));
  }

  /** Rebuilds the panel: only an arch has the curve row. */
  private void nextType(Button button) {
    session.setType(session.type().next());
    rebuildWidgets();
  }

  /**
   * Adds the arch's − / + pair that curves its deck up, apart from its feet.
   *
   * @return where its label goes, between the two buttons
   */
  private int curveButtons(int left, int inner, int y) {
    addRenderableWidget(
        Button.builder(Component.literal("−"), button -> curve(-DEPTH_STEP_HALF_BLOCKS))
            .bounds(left, y, BUTTON_SIZE, BUTTON_SIZE)
            .tooltip(Tooltip.create(Component.translatable(PREFIX + "curve.less")))
            .build());
    addRenderableWidget(
        Button.builder(Component.literal("+"), button -> curve(DEPTH_STEP_HALF_BLOCKS))
            .bounds(left + inner - BUTTON_SIZE, y, BUTTON_SIZE, BUTTON_SIZE)
            .tooltip(Tooltip.create(Component.translatable(PREFIX + "curve.more")))
            .build());
    refreshCurve();
    return y + (BUTTON_SIZE - font.lineHeight) / 2 + 1;
  }

  private void curve(int halfBlocks) {
    boolean hadStairs = deckHasStairs();
    Reshape result = session.adjustDeckRise(halfBlocks);
    LocalPlayer player = minecraft.player;
    if (result == Reshape.NEEDS_STAIRS && player != null) {
      player.sendOverlayMessage(Component.translatable(MESSAGE_PREFIX + "no_stairs"));
    }
    if (deckHasStairs() != hadStairs) {
      filter(query);
    }
    refreshCurve();
  }

  /** Labels the curve in half blocks, the unit of one click. */
  private void refreshCurve() {
    DeckPlan plan = session.plan();
    int rise = plan == null ? 0 : plan.shape().deckRiseHalfBlocks();
    curveLabel = Component.translatable(PREFIX + "curve", rise);
  }

  /** Forgets both ends so the plan stops showing, then closes the panel. */
  private void removeBridge() {
    session.clear();
    LocalPlayer player = minecraft.player;
    if (player != null) {
      player.sendOverlayMessage(Component.translatable(MESSAGE_PREFIX + "cleared"));
    }
    onClose();
  }

  private void reshape(int depthHalfBlocks, int screenSideways) {
    boolean hadStairs = deckHasStairs();
    tool.reshape(minecraft, depthHalfBlocks, screenSideways);
    if (deckHasStairs() != hadStairs) {
      // Stairs came or went: the materials without them leave or return to the list.
      filter(query);
    }
  }

  private boolean deckHasStairs() {
    DeckPlan plan = session.plan();
    return plan != null && plan.hasStairs();
  }

  /**
   * Adds a − / + pair for the rows on one side of the marked line.
   *
   * @return where that side's label goes, between the two buttons
   */
  private int rowButtons(String side, int left, int inner, int y, int screenSide) {
    addRenderableWidget(
        Button.builder(Component.literal("−"), button -> widen(screenSide, -ONE_BLOCK))
            .bounds(left, y, BUTTON_SIZE, BUTTON_SIZE)
            .tooltip(Tooltip.create(Component.translatable(PREFIX + "rows." + side + ".fewer")))
            .build());
    addRenderableWidget(
        Button.builder(Component.literal("+"), button -> widen(screenSide, ONE_BLOCK))
            .bounds(left + inner - BUTTON_SIZE, y, BUTTON_SIZE, BUTTON_SIZE)
            .tooltip(Tooltip.create(Component.translatable(PREFIX + "rows." + side + ".more")))
            .build());
    return y + (BUTTON_SIZE - font.lineHeight) / 2 + 1;
  }

  private void widen(int screenSide, int rows) {
    tool.widenSideways(minecraft, screenSide, rows);
    refreshWidth();
  }

  /** Labels the rows on each side as seen on screen (the camera stays still while open). */
  private void refreshWidth() {
    DeckWidth width = session.width();
    boolean mirrored = tool.deckRightToTheRight(minecraft) < 0;
    int screenLeftRows = mirrored ? width.rightRows() : width.leftRows();
    int screenRightRows = mirrored ? width.leftRows() : width.rightRows();
    leftRowsLabel = Component.translatable(PREFIX + "rows.left", screenLeftRows);
    rightRowsLabel = Component.translatable(PREFIX + "rows.right", screenRightRows);
  }

  private void filter(String text) {
    query = text;
    MaterialList list = materials;
    if (list == null) {
      return;
    }
    String lowerCase = text.trim().toLowerCase(Locale.ROOT);
    String chosen = session.materialSlabId();
    // A deck with stairs only offers materials that have them (user's choice, 2026-12-18).
    boolean needsStairs = deckHasStairs();
    List<MaterialEntry> shown = new ArrayList<>();
    @Nullable MaterialEntry selected = null;
    for (DeckMaterial material : DeckMaterials.all()) {
      if (material.matches(lowerCase) && (!needsStairs || material.hasStairs())) {
        MaterialEntry entry = new MaterialEntry(material, list);
        shown.add(entry);
        if (material.slabId().toString().equals(chosen)) {
          selected = entry;
        }
      }
    }
    list.show(shown, selected);
  }

  private void saveToLitematica() {
    LocalPlayer player = minecraft.player;
    DeckPlan plan = session.plan();
    if (player == null || plan == null) {
      return;
    }
    BridgeBlocks deck = BridgeBlocks.of(session, plan);
    String fileName = FILE_PREFIX + FILE_TIME.format(LocalDateTime.now());
    LitematicaBridge.Outcome outcome =
        litematica.saveAndPlace(deck, fileName, player.getName().getString());
    switch (outcome) {
      case DONE ->
          player.sendOverlayMessage(
              Component.translatable(MESSAGE_PREFIX + "litematica.done", fileName));
      case FAILED ->
          player.sendOverlayMessage(Component.translatable(MESSAGE_PREFIX + "litematica.failed"));
      case DISABLED -> {
        player.sendOverlayMessage(Component.translatable(MESSAGE_PREFIX + "litematica.disabled"));
        Button button = saveToLitematica;
        if (button != null) {
          button.visible = false;
        }
      }
    }
  }

  /** The materials shown, one row each: the slab and its block as icons, then the slab's name. */
  private final class MaterialList extends ObjectSelectionList<MaterialEntry> {
    MaterialList(Minecraft minecraft, int width, int height, int y) {
      super(minecraft, width, height, y, ROW_HEIGHT);
    }

    void show(List<MaterialEntry> entries, @Nullable MaterialEntry selected) {
      replaceEntries(entries);
      // New rows are laid out from the current scroll: start from the top, then show the choice.
      setScrollAmount(0.0);
      setSelected(selected);
    }

    @Override
    public int getRowWidth() {
      return getWidth() - scrollbarWidth() - 2 * GAP;
    }

    @Override
    public int getRowLeft() {
      return getX() + GAP;
    }

    @Override
    protected int scrollBarX() {
      return getRight() - scrollbarWidth();
    }
  }

  private final class MaterialEntry extends ObjectSelectionList.Entry<MaterialEntry> {
    private final DeckMaterial material;
    private final MaterialList list;
    private final Component name;
    private final FormattedCharSequence shownName;
    private final ItemStack slabIcon;
    private final ItemStack blockIcon;

    MaterialEntry(DeckMaterial material, MaterialList list) {
      this.material = material;
      this.list = list;
      this.name = material.slab().getName();
      int textWidth = list.getRowWidth() - 2 * (ICON_SIZE + GAP) - 2 * GAP;
      this.shownName = Language.getInstance().getVisualOrder(font.substrByWidth(name, textWidth));
      this.slabIcon = new ItemStack(material.slab());
      this.blockIcon = new ItemStack(material.fullBlock());
    }

    @Override
    public void extractContent(
        GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float partialTick) {
      int x = getContentX();
      int y = getContentY();
      graphics.item(slabIcon, x, y);
      graphics.item(blockIcon, x + ICON_SIZE + GAP, y);
      int textY = y + (ICON_SIZE - font.lineHeight) / 2 + 1;
      graphics.text(font, shownName, x + 2 * (ICON_SIZE + GAP) + GAP, textY, TEXT_COLOR);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      list.setSelected(this);
      session.setMaterial(material.slabId().toString(), material.hasStairs());
      return super.mouseClicked(event, doubleClick);
    }

    @Override
    public Component getNarration() {
      return name;
    }
  }
}
