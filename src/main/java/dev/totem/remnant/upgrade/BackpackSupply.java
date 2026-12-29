package dev.totem.remnant.upgrade;

import dev.totem.remnant.inventory.BackpackItemInteraction;
import dev.totem.remnant.inventory.BackpackLayout;
import dev.totem.remnant.item.TieredBackpackItem;
import dev.totem.remnant.upgrade.AutomationFilter.Channel;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.Set;

/** One pass per player per second, even when several bags are worn or carried. */
public final class BackpackSupply {
    private static final Set<Item> FOODS = Set.of(Items.BREAD, Items.APPLE, Items.CARROT, Items.BAKED_POTATO,
            Items.COOKED_BEEF, Items.COOKED_PORKCHOP, Items.COOKED_CHICKEN, Items.COOKED_MUTTON,
            Items.COOKED_RABBIT, Items.COOKED_COD, Items.COOKED_SALMON);

    private BackpackSupply() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 == 0)
                for (ServerPlayer player : server.getPlayerList().getPlayers()) supply(player);
        });
    }

    public static void supply(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || player.isCreative() || player.isUsingItem()
                || player.isSleeping()) return;
        var inventory = player.getInventory();
        boolean fed = false;
        boolean changed = false;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var pack = inventory.getItem(slot);
            if (!(pack.getItem() instanceof TieredBackpackItem tier)
                    || !pack.has(DataComponents.CUSTOM_DATA)) continue;
            var stored = pack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
            if (stored.size() == 0) continue;
            boolean refill = false;
            boolean feed = false;
            for (var upgrade : BackpackUpgradeData.read(pack, tier.tier().upgradeSlots())) {
                if (!(upgrade.getItem() instanceof BackpackUpgradeItem module)) continue;
                if (module.type() == BackpackUpgradeType.REFILL) refill = true;
                if (module.type() == BackpackUpgradeType.FEEDING && !fed && player.getFoodData().getFoodLevel() <= 16)
                    feed = true;
            }
            if (!refill && !feed || stored.size() > BackpackCapacity.configuredSlots(pack)) continue;
            var layout = BackpackLayout.read(pack);
            var contents = NonNullList.withSize(stored.size(), ItemStack.EMPTY);
            stored.copyInto(contents);
            var refillRules = refill ? AutomationFilter.read(pack, Channel.REFILL) : null;
            var foodRules = feed ? AutomationFilter.read(pack, Channel.FEEDING) : null;
            boolean dirty = false;
            for (int i = 0; i < contents.size(); i++) {
                var source = contents.get(i);
                if (source.isEmpty() || layout.locked(i)) continue;
                if (!fed && feed && foodRules.allows(source.getItem()) && FOODS.contains(source.getItem())
                        && ItemStack.isSameItemSameComponents(source, new ItemStack(source.getItem()))
                        && source.has(DataComponents.FOOD) && source.has(DataComponents.CONSUMABLE)) {
                    var meal = source.split(1);
                    meal.finishUsingItem(player.level(), player);
                    fed = true;
                    dirty = true;
                }
                if (!refill || source.isEmpty() || !source.isStackable() || !refillRules.allows(source.getItem())) continue;
                for (int hotbar = 0; hotbar < 9 && !source.isEmpty(); hotbar++) {
                    var stack = inventory.getItem(hotbar);
                    if (stack.isEmpty() || !ItemStack.isSameItemSameComponents(source, stack)) continue;
                    int amount = Math.min(source.getCount(), stack.getMaxStackSize() - stack.getCount());
                    if (amount <= 0) continue;
                    stack.grow(amount);
                    source.shrink(amount);
                    dirty = true;
                }
            }
            if (dirty) {
                pack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
                changed = true;
            }
        }
        if (changed) {
            inventory.setChanged();
            BackpackItemInteraction.refreshViews(player);
        }
    }
}
