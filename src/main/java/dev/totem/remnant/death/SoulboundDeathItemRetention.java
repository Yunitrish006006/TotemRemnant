package dev.totem.remnant.death;

import dev.totem.core.api.v1.death.DeathRetainedItemPolicy;
import dev.totem.remnant.TotemRemnant;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.Optional;
import java.util.List;
import java.util.LinkedHashSet;

import dev.totem.remnant.item.TieredBackpackItem;
import dev.totem.remnant.inventory.BackGear;
import net.minecraft.world.entity.EquipmentSlot;
import dev.totem.remnant.upgrade.BackpackUpgradeData;
import dev.totem.remnant.upgrade.BackpackUpgradeType;

/** Stages and restores one policy-authorized item without exposing Nexus classes to Remnant. */
public final class SoulboundDeathItemRetention {
    private SoulboundDeathItemRetention() {
    }

    public static boolean stageForDeath(ServerPlayer player) {
        Optional<DeathRetainedItemPolicy> policy = DeathRetainedItemPolicy.current();
        if (player == null || policy.isEmpty()) {
            return false;
        }

        SoulboundDeathItemSavedData data = data(player.level().getServer());
        if (data.pending(player.getUUID()).isPresent()) {
            return false;
        }

        Inventory inventory = player.getInventory();
        for (int slot : candidateSlots(inventory)) {
            ItemStack stack = inventory.getItem(slot);
            if (!authorized(policy.get(), player, stack) || vanishesOnDeath(stack)) {
                continue;
            }

            ItemStack retained = stack.copyWithCount(1);
            if (!data.putIfAbsent(player.getUUID(), retained, slot)) {
                return false;
            }
            if (stack.getCount() == 1) {
                inventory.setItem(slot, ItemStack.EMPTY);
            } else {
                stack.shrink(1);
            }
            inventory.setChanged();
            return true;
        }
        return false;
    }

    /** Deterministic player-controlled priority without scanning nested containers. */
    static List<Integer> candidateSlots(Inventory inventory) {
        LinkedHashSet<Integer> ordered = new LinkedHashSet<>();
        addIfValid(ordered, inventory, inventory.getSelectedSlot());
        addIfValid(ordered, inventory, Inventory.SLOT_OFFHAND);
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            addIfValid(ordered, inventory, slot);
        }
        for (int slot = Inventory.getSelectionSize(); slot < inventory.getContainerSize(); slot++) {
            addIfValid(ordered, inventory, slot);
        }
        return List.copyOf(ordered);
    }

    /** Consumes every installed one-use charge and stages those backpacks before normal death capture. */
    public static int stageChargedBackpacksForDeath(ServerPlayer player) {
        if (player == null) return 0;
        Inventory inventory = player.getInventory();
        SoulboundDeathItemSavedData data = data(player.level().getServer());
        int staged = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!(stack.getItem() instanceof TieredBackpackItem)
                    || !BackpackUpgradeData.has(stack, BackpackUpgradeType.SOULBOUND_CHARGE)) continue;
            ItemStack retained = stack.copyWithCount(1);
            if (!BackpackUpgradeData.consume(retained, BackpackUpgradeType.SOULBOUND_CHARGE)
                    || !data.add(player.getUUID(), retained, slot)) continue;
            inventory.setItem(slot, ItemStack.EMPTY);
            staged++;
        }
        if (staged > 0) inventory.setChanged();
        return staged;
    }

    public static boolean restoreAfterRespawn(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        SoulboundDeathItemSavedData data = data(player.level().getServer());
        List<SoulboundDeathItemSavedData.PendingItem> pending = data.pendingAll(player.getUUID());
        if (pending.isEmpty()) {
            return false;
        }
        Inventory inventory = player.getInventory();
        // Plan the whole restore before changing any slot. Never use armor or gear as overflow.
        var free = new LinkedHashSet<Integer>();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).isEmpty()) free.add(i);
        }
        int[] targets = new int[pending.size()];
        for (int i = 0; i < targets.length; i++) {
            var item = pending.get(i);
            int preferred = item.preferredSlot();
            var gear = BackGear.destination(item.stack());
            if (gear != null && Inventory.EQUIPMENT_SLOT_MAPPING.get(preferred) == EquipmentSlot.CHEST)
                preferred = gear == BackGear.PACK ? Inventory.SLOT_BODY_ARMOR : Inventory.SLOT_SADDLE;
            if ((preferred == Inventory.SLOT_BODY_ARMOR || preferred == Inventory.SLOT_SADDLE)
                    && !BackGear.accepts(player, Inventory.EQUIPMENT_SLOT_MAPPING.get(preferred), item.stack()))
                preferred = -1;
            targets[i] = free.remove(preferred) ? preferred : -1;
        }
        for (int i = 0; i < targets.length; i++) {
            if (targets[i] >= 0) continue;
            if (free.isEmpty() || free.getFirst() >= Inventory.INVENTORY_SIZE) {
                TotemRemnant.LOGGER.warn("Insufficient space for {} soulbound items", pending.size());
                return false;
            }
            targets[i] = free.removeFirst();
        }
        for (int i = 0; i < targets.length; i++) {
            var retained = pending.get(i);
            inventory.setItem(targets[i], retained.stack().copy());
            player.sendSystemMessage(Component.translatable(
                    "message.totem.remnant.soulbound_restored",
                    retained.stack().getHoverName()
            ));
        }
        inventory.setChanged();
        data.remove(player.getUUID());
        return true;
    }

    static boolean hasPending(ServerPlayer player) {
        return data(player.level().getServer()).pending(player.getUUID()).isPresent();
    }

    private static boolean authorized(
            DeathRetainedItemPolicy policy,
            ServerPlayer player,
            ItemStack stack
    ) {
        if (stack.isEmpty()) {
            return false;
        }
        try {
            return policy.shouldRetain(player, stack);
        } catch (RuntimeException exception) {
            TotemRemnant.LOGGER.warn(
                    "Death-retained item policy failed for {}",
                    player.getName().getString(),
                    exception
            );
            return false;
        }
    }

    private static void addIfValid(
            LinkedHashSet<Integer> ordered,
            Inventory inventory,
            int slot
    ) {
        if (slot >= 0 && slot < inventory.getContainerSize()) {
            ordered.add(slot);
        }
    }

    private static boolean vanishesOnDeath(ItemStack stack) {
        return EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP);
    }

    private static SoulboundDeathItemSavedData data(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(SoulboundDeathItemSavedData.TYPE);
    }
}
