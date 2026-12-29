package dev.totem.remnant.item;

import dev.totem.remnant.inventory.BackpackItemInteraction;
import dev.totem.remnant.upgrade.BackpackCapacity;
import dev.totem.remnant.upgrade.BackpackUpgradeData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.List;
import java.util.Optional;

/** Read-only preview of usable slots, in the same order as bundle-style withdrawal. */
public record BackpackTooltip(List<ItemStackTemplate> items, int selectedIndex, int capacity,
                              List<ItemStackTemplate> upgrades, int upgradeSlots) implements TooltipComponent {
    public static final int PAGE_SIZE = 12;

    public BackpackTooltip {
        items = List.copyOf(items);
        upgrades = List.copyOf(upgrades);
        if (capacity < 1 || capacity > 72 || items.size() > capacity
                || upgradeSlots < 1 || upgradeSlots > 4 || upgrades.size() > upgradeSlots
                || (items.isEmpty() ? selectedIndex != -1 : selectedIndex < 0 || selectedIndex >= items.size())) {
            throw new IllegalArgumentException("Invalid backpack preview");
        }
    }

    public static Optional<TooltipComponent> from(ItemStack bag) {
        if (!(bag.getItem() instanceof TieredBackpackItem tiered)) return Optional.empty();
        int slots = tiered.tier().upgradeSlots();
        var upgrades = BackpackUpgradeData.read(bag, slots).stream().filter(stack -> !stack.isEmpty())
                .map(ItemStackTemplate::fromNonEmptyStack).toList();
        var choices = BackpackItemInteraction.choices(bag);
        var contents = bag.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
                .itemCopies().limit(72).toList();
        var items = choices.stream().map(index -> ItemStackTemplate.fromNonEmptyStack(contents.get(index))).toList();
        return Optional.of(new BackpackTooltip(items, choices.indexOf(BackpackItemInteraction.selected(bag)),
                BackpackCapacity.configuredSlots(bag), upgrades, slots));
    }

    public int firstShownIndex() { return Math.max(0, selectedIndex) / PAGE_SIZE * PAGE_SIZE; }
    public int currentPage() { return firstShownIndex() / PAGE_SIZE + 1; }
    public int pageCount() { return Math.max(1, Math.ceilDiv(items.size(), PAGE_SIZE)); }
    public List<ItemStackTemplate> shownItems() {
        return items.subList(firstShownIndex(), Math.min(items.size(), firstShownIndex() + PAGE_SIZE));
    }
}
