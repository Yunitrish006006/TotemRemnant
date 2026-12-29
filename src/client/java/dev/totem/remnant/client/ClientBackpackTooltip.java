package dev.totem.remnant.client;

import dev.totem.remnant.item.BackpackTooltip;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;

/** Uses the native bundle slot sprites and integer geometry with backpack slot semantics. */
public final class ClientBackpackTooltip implements ClientTooltipComponent {
    private static final int COLUMNS = 4;
    private static final int SLOT_SIZE = 24;
    private static final Identifier SLOT = Identifier.withDefaultNamespace("container/bundle/slot_background");
    private static final Identifier SELECTED_BACK = Identifier.withDefaultNamespace("container/bundle/slot_highlight_back");
    private static final Identifier SELECTED_FRONT = Identifier.withDefaultNamespace("container/bundle/slot_highlight_front");
    private final BackpackTooltip contents;

    public ClientBackpackTooltip(BackpackTooltip contents) { this.contents = contents; }
    private Component capacity() {
        return Component.translatable("tooltip.totem.backpack.capacity", contents.items().size(), contents.capacity());
    }

    private Component modules() {
        return Component.translatable("tooltip.totem.backpack.modules", contents.upgrades().size(), contents.upgradeSlots());
    }

    private Component page() {
        return Component.translatable("tooltip.totem.backpack.page", contents.currentPage(), contents.pageCount());
    }

    private static final Component CONTROLS = Component.translatable("tooltip.totem.backpack.preview_controls");

    @Override public int getWidth(Font font) {
        int header = font.width(capacity()) + (contents.pageCount() > 1 ? 12 + font.width(page()) : 0);
        int modules = font.width(modules()) + 6 + 18 * contents.upgrades().size();
        return Math.max(Math.max(header, modules), Math.max(COLUMNS * SLOT_SIZE, font.width(CONTROLS)));
    }

    @Override public int getHeight(Font font) {
        return font.lineHeight + 24 + rows() * SLOT_SIZE + (rows() > 0 ? font.lineHeight + 3 : 0);
    }

    @Override public boolean showTooltipWithItemInHand() { return true; }
    private int rows() { return (contents.shownItems().size() + COLUMNS - 1) / COLUMNS; }

    @Override public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor graphics) {
        graphics.text(font, capacity(), x, y, 0xFFFFFFFF);
        if (contents.pageCount() > 1) {
            Component page = page();
            graphics.text(font, page, x + width - font.width(page), y, 0xFFAAAAAA);
        }
        y += font.lineHeight + 2;
        graphics.text(font, modules(), x, y + 4, 0xFFFFD980);
        int start = x + width - 18 * contents.upgrades().size();
        for (int i = 0; i < contents.upgrades().size(); i++) {
            graphics.item(contents.upgrades().get(i).create(), start + i * 18, y, i);
        }
        y += 20;
        int left = x + (width - COLUMNS * SLOT_SIZE) / 2;
        var shown = contents.shownItems();
        for (int i = 0; i < shown.size(); i++) {
            int sx = left + i % COLUMNS * SLOT_SIZE;
            int sy = y + i / COLUMNS * SLOT_SIZE;
            boolean selected = contents.firstShownIndex() + i == contents.selectedIndex();
            var item = shown.get(i).create();
            graphics.blitSprite(GuiPipeline.TEXTURED, selected ? SELECTED_BACK : SLOT, sx, sy, SLOT_SIZE, SLOT_SIZE);
            graphics.item(item, sx + 4, sy + 4, i);
            graphics.itemDecorations(font, item, sx + 4, sy + 4);
            if (selected) graphics.blitSprite(GuiPipeline.TEXTURED, SELECTED_FRONT, sx, sy, SLOT_SIZE, SLOT_SIZE);
        }
        if (!shown.isEmpty()) {
            graphics.text(font, CONTROLS, x, y + rows() * SLOT_SIZE + 3, 0xFFAAAAAA);
        }
    }
}
