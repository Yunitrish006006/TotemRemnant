package dev.totem.remnant.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import dev.totem.remnant.inventory.BackpackMenu;
import dev.totem.remnant.inventory.BackpackLayout;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.world.item.Item;
import net.minecraft.core.registries.BuiltInRegistries;
import java.util.Locale;
import dev.totem.remnant.inventory.AutomationControls;
import dev.totem.remnant.upgrade.AutomationFilter;
import dev.totem.remnant.upgrade.AutomationFilter.Channel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import dev.totem.core.api.v1.client.observer.ObserverReadOnlyScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.PreeditEvent;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import dev.totem.remnant.upgrade.BackpackUpgradeType;

/** Vanilla-styled backpack with adjacent upgrade and embedded crafting panels. */
public final class BackpackScreen extends AbstractContainerScreen<BackpackMenu>
        implements ObserverReadOnlyScreen {
    private static final Identifier CONTAINER_BACKGROUND =
            Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final Identifier SLOT_SPRITE = Identifier.withDefaultNamespace("container/slot");
    private static final Identifier CRAFTING_BACKGROUND =
            Identifier.withDefaultNamespace("textures/gui/container/crafting_table.png");
    private static final int UPGRADE_PANEL_HEIGHT = 40;
    private static final int CRAFTING_PANEL_HEIGHT = 78;
    private static final int BACKGROUND = 0xFFC6C6C6;
    private static final int BORDER_OUTER = 0xFF000000;
    private static final int BORDER_LIGHT = 0xFFFFFFFF;
    private static final int BORDER_DARK = 0xFF555555;
    private static final int MAX_VISIBLE_ROWS = 6;
    private static final int SCROLL_TRACK_X = 171;
    private static final int SCROLL_TRACK_WIDTH = 4;
    public static final int ENDER_BUTTON_X = -22;
    public static final int ENDER_BUTTON_Y = 17;

    private final BackpackMenu backpackMenu;
    private final int visibleRows;
    private int firstVisibleRow;
    private Button enderAccessButton;
    private Button equipButton;
    private EditBox search;
    private String query = "";
    private int[] remoteMatches = new int[4];
    private Button channelButton, powerButton, modeButton;
    private Channel selectedChannel = Channel.PICKUP;
    private static final int FILTER_HEIGHT = 66;
    private final boolean observerReadOnly;
    private final Runnable observerStop;
    private boolean stopped;
    private dev.totem.core.api.v1.client.observer.ObserverRemoteCursor remoteCursor;

    void setRemoteCursor(dev.totem.core.api.v1.client.observer.ObserverRemoteCursor cursor) {
        if (observerReadOnly) remoteCursor = cursor;
    }

    @Override public void extractCarriedItem(GuiGraphicsExtractor graphics) {
        if (!observerReadOnly) {
            super.extractCarriedItem(graphics);
        } else if (remoteCursor != null && !menu.getCarried().isEmpty()) {
            int x = (int) remoteCursor.screenX(0, width) - 8;
            int y = (int) remoteCursor.screenY(0, height) - 8;
            graphics.item(menu.getCarried(), x, y);
            graphics.itemDecorations(font, menu.getCarried(), x, y);
        }
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        if (remoteCursor != null) {
            int x = (int) remoteCursor.screenX(0, width);
            int y = (int) remoteCursor.screenY(0, height);
            graphics.fill(x - 3, y, x + 4, y + 1, 0xFFFFFFFF);
            graphics.fill(x, y - 3, x + 1, y + 4, 0xFFFFFFFF);
        }
    }

    public BackpackScreen(BackpackMenu menu, Inventory inventory, Component title) {
        this(menu, inventory, title, false, () -> { });
    }

    public BackpackScreen(BackpackMenu menu, Inventory inventory, Component title,
                          boolean observerReadOnly, Runnable observerStop) {
        super(menu, inventory, title, 176, 114 + Math.min(menu.getRowCount(), MAX_VISIBLE_ROWS) * 18);
        this.backpackMenu = menu;
        this.visibleRows = Math.min(menu.getRowCount(), MAX_VISIBLE_ROWS);
        this.observerReadOnly = observerReadOnly;
        this.observerStop = observerStop;
        this.inventoryLabelY = this.imageHeight - 94;
        applyScrollLayout();
    }

    @Override
    protected void init() {
        super.init();
        // Centre the backpack and both side panels as one combined interface.
        if (!backpackMenu.isDeathBackpack()) leftPos -= (BackpackMenu.CRAFTING_PANEL_X
                + BackpackMenu.CRAFTING_PANEL_WIDTH - imageWidth) / 2;
        updateSlotWidgets();
        enderAccessButton = Button.builder(Component.literal("◈"), ignored -> {
                    if (!observerReadOnly && minecraft != null && minecraft.gameMode != null) {
                        minecraft.gameMode.handleInventoryButtonClick(
                                menu.containerId, BackpackMenu.ENDER_ACCESS_BUTTON_ID);
                    }
                })
                .bounds(leftPos + ENDER_BUTTON_X, topPos + ENDER_BUTTON_Y, 20, 18)
                .tooltip(Tooltip.create(Component.translatable(
                        "container.totem.backpack.ender_access")))
                .build();
        enderAccessButton.setVisible(backpackMenu.hasUpgrade(BackpackUpgradeType.ENDER_ACCESS));
        enderAccessButton.active = !observerReadOnly;
        addRenderableWidget(enderAccessButton);
        if (!backpackMenu.isDeathBackpack()) {
            search = new EditBox(font, leftPos + 89, topPos + inventoryLabelY, 77, 10,
                    Component.translatable("container.totem.layout.search"));
            search.setBordered(false);
            search.setMaxLength(48);
            search.setHint(Component.translatable("container.totem.layout.search"));
            search.setTooltip(Tooltip.create(Component.translatable("container.totem.layout.help")));
            search.active = !observerReadOnly;
            search.setValue(observerReadOnly ? (remoteMatches[0] == 0 ? "" : "…") : query);
            search.setResponder(value -> query = value);
            addRenderableWidget(search);
            int x = leftPos + BackpackMenu.UPGRADE_PANEL_X + 6;
            channelButton = addRenderableWidget(Button.builder(Component.empty(), button -> {
                if (observerReadOnly) return;
                selectedChannel = otherChannel();
                refreshControls();
            }).bounds(x, 0, 60, 16).build());
            powerButton = addRenderableWidget(Button.builder(Component.empty(), button -> sendControl(AutomationControls.TOGGLE))
                    .bounds(x + 61, 0, 29, 16).build());
            modeButton = addRenderableWidget(Button.builder(Component.empty(), button -> sendControl(AutomationControls.CYCLE))
                    .bounds(x, 0, 90, 16).tooltip(Tooltip.create(automationText("help"))).build());
            refreshControls();
        }
        if (backpackMenu.isDeathBackpack()) {
            equipButton = Button.builder(Component.translatable("container.totem.death_backpack.equip"), ignored -> {
                if (!observerReadOnly && minecraft != null && minecraft.gameMode != null)
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, BackpackMenu.EQUIP_BUTTON_ID);
            }).bounds(leftPos + 88, topPos - 23, 88, 20)
                    .tooltip(Tooltip.create(Component.translatable("container.totem.death_backpack.equip.tooltip"))).build();
            equipButton.active = !observerReadOnly;
            addRenderableWidget(equipButton);
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshControls();
        if (enderAccessButton != null) {
            enderAccessButton.setVisible(backpackMenu.hasUpgrade(
                    BackpackUpgradeType.ENDER_ACCESS));
        }
    }

    // The typed text stays on this client. Observers receive only the resulting display mask.
    int[] searchMatches() {
        if (observerReadOnly) return remoteMatches;
        int[] mask = new int[4];
        String term = query.strip().toLowerCase(Locale.ROOT);
        if (term.isEmpty()) return mask;
        mask[0] = 1;
        for (int i = 0; i < Math.min(menu.backpackSlotCount(), BackpackLayout.LIMIT); i++) {
            var stack = menu.getSlot(i).getItem();
            if (!stack.isEmpty() && (stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(term)
                    || BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().contains(term)))
                mask[1 + i / 32] |= 1 << (i % 32);
        }
        return mask;
    }

    void applyMatches(int[] matches) {
        if (!observerReadOnly) return;
        remoteMatches = matches.clone();
        if (search != null) search.setValue(matches[0] == 0 ? "" : "…");
    }

    @Override protected void extractSlots(GuiGraphicsExtractor graphics) {
        super.extractSlots(graphics);
        if (menu.isDeathBackpack()) return;
        var matches = searchMatches();
        for (int i = firstVisibleRow * 9; i < Math.min(BackpackLayout.LIMIT, (firstVisibleRow + visibleRows) * 9); i++) {
            var slot = menu.getSlot(i);
            int x = leftPos + slot.x;
            int y = topPos + slot.y;
            int rule = menu.layout().rule(i);
            if (rule != 0) {
                boolean pinned = rule == BackpackLayout.LOCKED;
                int color = pinned ? 0xFFFFD647 : 0xFF69FFF3;
                if (!slot.hasItem()) {
                    if (!pinned) {
                        graphics.item(new ItemStack(Item.byId(rule)), x, y);
                        graphics.fill(x, y, x + 16, y + 16, 0x998B8B8B);
                    }
                    if (insidePanel(graphics.mouseX(), graphics.mouseY(), x, y, 16, 16))
                        graphics.setTooltipForNextFrame(pinned ? Component.translatable("container.totem.layout.pin")
                                : Component.translatable("container.totem.layout.memory", new ItemStack(Item.byId(rule)).getHoverName()),
                                graphics.mouseX(), graphics.mouseY());
                }
                graphics.fill(x, y, x + 5, y + 2, color);
                graphics.fill(x, y, x + 2, y + 5, color);
            }
            if (matches[0] != 0) {
                if ((matches[1 + i / 32] & (1 << (i % 32))) == 0)
                    graphics.fill(x, y, x + 16, y + 16, 0xA0303030);
                else graphics.outline(x - 1, y - 1, 18, 18, 0xFFFFFF70);
            }
        }
    }

    private static Component automationText(String key) {
        return Component.translatable("container.totem.automation." + key);
    }

    private int controlsTop() {
        return topPos + (menu.isCraftingEnabled() ? 120 : 41);
    }

    private Channel otherChannel() {
        var channels = Channel.values();
        for (int offset = 1; offset < channels.length; offset++) {
            var candidate = channels[(selectedChannel.ordinal() + offset) % channels.length];
            if (menu.hasUpgrade(candidate.module)) return candidate;
        }
        return selectedChannel;
    }

    public Channel selectedChannel() {
        if (!menu.hasUpgrade(selectedChannel.module))
            selectedChannel = otherChannel();
        return selectedChannel;
    }

    private boolean showControls() {
        return !menu.isDeathBackpack() && menu.hasUpgrade(selectedChannel().module);
    }

    private void sendControl(int action) {
        if (!observerReadOnly && showControls() && minecraft.gameMode != null)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, AutomationControls.button(selectedChannel, action));
    }

    private void refreshControls() {
        if (channelButton == null) return;
        boolean visible = showControls();
        channelButton.setVisible(visible);
        powerButton.setVisible(visible);
        modeButton.setVisible(visible);
        if (!visible) return;
        var filter = menu.automation().filter(selectedChannel);
        boolean cycle = otherChannel() != selectedChannel;
        var label = automationText(selectedChannel.name().toLowerCase(java.util.Locale.ROOT));
        channelButton.setMessage(cycle ? label.copy().append(" >") : label);
        channelButton.setTooltip(cycle ? Tooltip.create(automationText("next")) : null);
        channelButton.active = cycle && !observerReadOnly;
        powerButton.active = modeButton.active = !observerReadOnly;
        powerButton.setMessage(automationText(filter.enabled() ? "on" : "off"));
        modeButton.setMessage(automationText(switch (filter.mode()) {
            case DEFAULT -> switch (selectedChannel) {
                case PICKUP -> "matching";
                case COMPACTION -> "all";
                case REFILL, FEEDING -> "any";
            };
            case ALLOW -> "allow";
            case DENY -> "deny";
        }));
        channelButton.setY(controlsTop() + 5);
        powerButton.setY(controlsTop() + 5);
        modeButton.setY(controlsTop() + 23);
    }

    void applyObserverView(Channel channel, int row) {
        if (!observerReadOnly) return;
        selectedChannel = channel;
        firstVisibleRow = Math.clamp(row, 0, maxScrollRows());
        applyScrollLayout();
        if (channelButton != null) updateSlotWidgets();
        refreshControls();
    }

    public Button equipButton() { return equipButton; }

    /** Storage viewport and its frame, excluding player inventory and functional panels. */
    public boolean containsStorage(double mouseX, double mouseY) {
        return insidePanel(mouseX, mouseY, leftPos, topPos, imageWidth, 17 + visibleRows * 18);
    }

    public boolean isEnderAccessButtonVisible() {
        return enderAccessButton != null && enderAccessButton.isVisible();
    }

    @Override
    public boolean hasClickedOutside(double mouseX, double mouseY) {
        int left = leftPos, top = topPos;
        if (!super.hasClickedOutside(mouseX, mouseY)) {
            return false;
        }
        if (backpackMenu.isDeathBackpack()) return equipButton == null || !equipButton.isMouseOver(mouseX, mouseY);
        if (insidePanel(mouseX, mouseY, left + BackpackMenu.UPGRADE_PANEL_X, top,
                BackpackMenu.UPGRADE_PANEL_WIDTH, UPGRADE_PANEL_HEIGHT)) {
            return false;
        }
        if (showControls() && insidePanel(mouseX, mouseY, left + BackpackMenu.UPGRADE_PANEL_X,
                controlsTop(), BackpackMenu.UPGRADE_PANEL_WIDTH, FILTER_HEIGHT)) return false;
        return !backpackMenu.isCraftingEnabled()
                || !insidePanel(mouseX, mouseY,
                left + BackpackMenu.CRAFTING_PANEL_X,
                top + BackpackMenu.CRAFTING_PANEL_Y,
                BackpackMenu.CRAFTING_PANEL_WIDTH,
                CRAFTING_PANEL_HEIGHT);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (observerReadOnly) return true;
        if (verticalAmount != 0.0D && maxScrollRows() > 0
                && isHovering(7, 17, 164, visibleRows * 18 + 2, mouseX, mouseY)) {
            int direction = verticalAmount > 0.0D ? -1 : 1;
            int nextRow = Math.max(0, Math.min(maxScrollRows(), firstVisibleRow + direction));
            if (nextRow != firstVisibleRow) {
                firstVisibleRow = nextRow;
                quickCraftSlots.clear();
                applyScrollLayout();
                updateSlotWidgets();
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (observerReadOnly) return true;
        if (search != null && !search.isMouseOver(event.x(), event.y()) && search.isFocused()) setFocused(null);
        if (!menu.isDeathBackpack() && event.hasAltDown()
                && (event.button() == InputConstants.MOUSE_BUTTON_LEFT || event.button() == InputConstants.MOUSE_BUTTON_RIGHT)
                && insidePanel(event.x(), event.y(), leftPos + 7, topPos + 17, 162, visibleRows * 18)) {
            int col = (int) (event.x() - leftPos - 7) / 18;
            int row = firstVisibleRow + (int) (event.y() - topPos - 17) / 18;
            int index = row * 9 + col;
            if (minecraft.gameMode != null && index < BackpackLayout.LIMIT)
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
                        (event.button() == InputConstants.MOUSE_BUTTON_LEFT ? BackpackLayout.PIN : BackpackLayout.REMEMBER) + index);
            return true;
        }
        int x = leftPos + BackpackMenu.UPGRADE_PANEL_X + 6;
        if (showControls() && insidePanel(event.x(), event.y(), x, controlsTop() + 42, 90, 18)) {
            int slot = (int) (event.x() - x) / 18;
            if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) sendControl(AutomationControls.CLEAR + slot);
            else if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && !menu.getCarried().isEmpty()) sendControl(AutomationControls.SET + slot);
            return true;
        }
        return super.mouseClicked(event, doubled);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return observerReadOnly || super.mouseDragged(event, dragX, dragY);
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        return observerReadOnly || super.mouseReleased(event);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (!observerReadOnly && search != null && search.isFocused()) {
            if (event.key() == InputConstants.KEY_ESCAPE || event.key() == InputConstants.KEY_RETURN) setFocused(null);
            else search.keyPressed(event);
            return true;
        }
        if (!observerReadOnly) return super.keyPressed(event);
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) onClose();
        return true;
    }

    @Override public boolean charTyped(CharacterEvent event) {
        return observerReadOnly || super.charTyped(event);
    }

    @Override public boolean preeditUpdated(PreeditEvent event) {
        return observerReadOnly || super.preeditUpdated(event);
    }

    @Override public void onClose() {
        if (!observerReadOnly) super.onClose();
        else if (!stopped) {
            stopped = true;
            observerStop.run();
        }
    }

    @Override public boolean keyReleased(KeyEvent event) {
        return observerReadOnly || super.keyReleased(event);
    }

    @Override public void removed() {
        if (!observerReadOnly) super.removed();
    }

    @Override public boolean totem$isObserverReadOnly() { return observerReadOnly; }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics) {
        super.extractBackground(graphics);
        int storageHeight = visibleRows * 18 + 17;
        // A fixed six-row viewport keeps expanded backpacks at the normal GUI scale.
        graphics.blit(GuiPipeline.TEXTURED, CONTAINER_BACKGROUND,
                leftPos, topPos, 0.0F, 0.0F, imageWidth, 17, 256, 256);
        for (int row = 0; row < visibleRows; row++) {
            graphics.blit(GuiPipeline.TEXTURED, CONTAINER_BACKGROUND,
                    leftPos, topPos + 17 + row * 18, 0.0F, 17.0F,
                    imageWidth, 18, 256, 256);
        }
        graphics.blit(GuiPipeline.TEXTURED, CONTAINER_BACKGROUND,
                leftPos, topPos + storageHeight, 0.0F, 126.0F,
                imageWidth, 96, 256, 256);
        renderScrollbar(graphics);
        if (backpackMenu.isDeathBackpack()) return;
        int field = topPos + inventoryLabelY;
        graphics.fill(leftPos + 86, field - 2, leftPos + 169, field + 10, 0xFF555555);
        graphics.fill(leftPos + 87, field - 1, leftPos + 168, field + 9, 0xFF191919);
        int left = leftPos + BackpackMenu.UPGRADE_PANEL_X;
        int top = topPos;
        if (showControls()) {
            int y = controlsTop();
            renderPanelBackground(graphics, left, y, BackpackMenu.UPGRADE_PANEL_WIDTH, FILTER_HEIGHT);
            var samples = menu.automation().filter(selectedChannel).samples();
            for (int i = 0; i < AutomationFilter.SIZE; i++) {
                int x = left + 6 + i * 18;
                graphics.blitSprite(GuiPipeline.TEXTURED, SLOT_SPRITE, x, y + 42, 18, 18);
                if (samples.get(i) != Items.AIR) graphics.item(new ItemStack(samples.get(i)), x + 1, y + 43);
            }
        }
        renderPanelBackground(graphics, left, top,
                BackpackMenu.UPGRADE_PANEL_WIDTH, UPGRADE_PANEL_HEIGHT);
        int slotStart = left
                + (BackpackMenu.UPGRADE_PANEL_WIDTH - backpackMenu.upgradeSlotCount() * 18) / 2;
        for (int index = 0; index < backpackMenu.upgradeSlotCount(); index++) {
            graphics.blitSprite(GuiPipeline.TEXTURED, SLOT_SPRITE,
                    slotStart + index * 18, topPos + 17, 18, 18);
        }

        if (backpackMenu.isCraftingEnabled()) {
            int craftingLeft = leftPos + BackpackMenu.CRAFTING_PANEL_X;
            int craftingTop = topPos + BackpackMenu.CRAFTING_PANEL_Y;
            renderPanelBackground(graphics, craftingLeft, craftingTop,
                    BackpackMenu.CRAFTING_PANEL_WIDTH, CRAFTING_PANEL_HEIGHT);
            for (int row = 0; row < 3; row++) {
                for (int column = 0; column < 3; column++) {
                    graphics.blitSprite(GuiPipeline.TEXTURED, SLOT_SPRITE,
                            leftPos + BackpackMenu.CRAFTING_GRID_X + column * 18,
                            topPos + BackpackMenu.CRAFTING_GRID_Y + row * 18, 18, 18);
                }
            }
            graphics.blit(GuiPipeline.TEXTURED, CRAFTING_BACKGROUND,
                    craftingLeft + 62, craftingTop + 34, 89.0F, 34.0F,
                    22, 15, 256, 256);
            graphics.blitSprite(GuiPipeline.TEXTURED, SLOT_SPRITE,
                    leftPos + BackpackMenu.CRAFTING_RESULT_X,
                    topPos + BackpackMenu.CRAFTING_RESULT_Y, 18, 18);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics) {
        super.extractLabels(graphics);
        if (backpackMenu.isDeathBackpack()) return;
        Component label = Component.translatable("container.totem.backpack.upgrades");
        graphics.text(font, label,
                BackpackMenu.UPGRADE_PANEL_X
                        + (BackpackMenu.UPGRADE_PANEL_WIDTH - font.width(label)) / 2,
                6, 0xFF404040, false);
        if (backpackMenu.isCraftingEnabled()) {
            Component craftingLabel = Component.translatable("container.totem.backpack.crafting");
            graphics.text(font, craftingLabel,
                    BackpackMenu.CRAFTING_PANEL_X
                            + (BackpackMenu.CRAFTING_PANEL_WIDTH - font.width(craftingLabel)) / 2,
                    BackpackMenu.CRAFTING_PANEL_Y + 6, 0xFF404040, false);
        }
    }

    private static void renderPanelBackground(GuiGraphicsExtractor graphics,
                                              int left, int top, int width, int height) {
        graphics.fill(left, top, left + width, top + height, BACKGROUND);
        graphics.outline(left, top, width, height, BORDER_OUTER);
        graphics.horizontalLine(left + 1, left + width - 2, top + 1, BORDER_LIGHT);
        graphics.horizontalLine(left + 2, left + width - 3, top + 2, BORDER_LIGHT);
        graphics.verticalLine(left + 1, top + 1, top + height - 2, BORDER_LIGHT);
        graphics.verticalLine(left + 2, top + 2, top + height - 3, BORDER_LIGHT);
        graphics.horizontalLine(left + 2, left + width - 2, top + height - 2, BORDER_DARK);
        graphics.horizontalLine(left + 3, left + width - 3, top + height - 3, BORDER_DARK);
        graphics.verticalLine(left + width - 2, top + 2, top + height - 2, BORDER_DARK);
        graphics.verticalLine(left + width - 3, top + 3, top + height - 3, BORDER_DARK);
    }

    private static boolean insidePanel(double mouseX, double mouseY,
                                       int left, int top, int width, int height) {
        return mouseX >= left && mouseX < left + width
                && mouseY >= top && mouseY < top + height;
    }

    public int firstVisibleRow() {
        return firstVisibleRow;
    }

    private int maxScrollRows() {
        return Math.max(0, backpackMenu.getRowCount() - visibleRows);
    }

    private void applyScrollLayout() {
        backpackMenu.applyClientScrollLayout(firstVisibleRow, visibleRows);
    }

    private void renderScrollbar(GuiGraphicsExtractor graphics) {
        int maxScroll = maxScrollRows();
        if (maxScroll == 0) return;
        int trackTop = topPos + 18;
        int trackHeight = visibleRows * 18 - 2;
        int thumbHeight = Math.max(18,
                trackHeight * visibleRows / backpackMenu.getRowCount());
        int travel = trackHeight - thumbHeight;
        int thumbTop = trackTop + travel * firstVisibleRow / maxScroll;
        int trackLeft = leftPos + SCROLL_TRACK_X;
        graphics.fill(trackLeft, trackTop,
                trackLeft + SCROLL_TRACK_WIDTH, trackTop + trackHeight, 0xFF555555);
        graphics.fill(trackLeft + 1, thumbTop,
                trackLeft + SCROLL_TRACK_WIDTH, thumbTop + thumbHeight, 0xFFC6C6C6);
        graphics.verticalLine(trackLeft, thumbTop, thumbTop + thumbHeight - 1, 0xFFFFFFFF);
    }
}
