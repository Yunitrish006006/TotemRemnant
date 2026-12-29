package dev.totem.remnant.upgrade;

import dev.totem.remnant.inventory.BackpackItemInteraction;
import dev.totem.remnant.inventory.PortableContainerPolicy;
import dev.totem.remnant.item.TieredBackpackItem;
import dev.totem.remnant.inventory.BackpackLayout;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/** Redirects incoming stackable items by exact variant or an active compaction route. */
public final class BackpackMatchingPickup {
    private BackpackMatchingPickup() {
    }

    public static boolean deposit(Inventory inventory, ItemStack incoming) {
        if (incoming.isEmpty() || incoming.getMaxStackSize() <= 1
                || !(inventory.player.level() instanceof ServerLevel level)
                || !PortableContainerPolicy.mayInsertIntoBackpack(level, incoming)) return false;
        int originalCount = incoming.getCount();
        for (int inventorySlot = 0; inventorySlot < inventory.getContainerSize() && !incoming.isEmpty(); inventorySlot++) {
            ItemStack backpack = inventory.getItem(inventorySlot);
            if (!(backpack.getItem() instanceof TieredBackpackItem)
                    || !BackpackUpgradeData.has(backpack, BackpackUpgradeType.MATCHING_PICKUP)) continue;
            var filter = AutomationFilter.read(backpack, AutomationFilter.Channel.PICKUP);
            if (!filter.allows(incoming.getItem())) continue;
            int capacity = BackpackCapacity.configuredSlots(backpack);
            var stored = backpack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
            // Recovery rows remain readable but automation must never rewrite or truncate them.
            if (stored.size() > capacity) continue;
            NonNullList<ItemStack> contents = NonNullList.withSize(capacity, ItemStack.EMPTY);
            stored.copyInto(contents);
            var layout = BackpackLayout.read(backpack);
            boolean knownVariant = layout.remembers(incoming.getItem(), capacity) || filter.mode() != AutomationFilter.Mode.DEFAULT
                    || contents.stream().anyMatch(
                    stack -> ItemStack.isSameItemSameComponents(stack, incoming));
            if (!knownVariant && !(BackpackUpgradeData.has(backpack, BackpackUpgradeType.COMPACTION)
                    && BackpackCompaction.matchesCompacted(level, backpack, incoming, contents))) continue;

            if (layout.insert(contents, capacity, incoming)) {
                backpack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
                BackpackCompaction.compactIfEnabled(level, backpack);
            }
        }
        if (incoming.getCount() == originalCount) return false;
        inventory.setChanged();
        BackpackItemInteraction.refreshViews(inventory.player);
        return true;
    }
}
