package dev.totem.remnant.inventory;

import dev.totem.remnant.item.TieredBackpackItem;
import dev.totem.remnant.mixin.AbstractContainerMenuInvoker;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ArmorSlot;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The player inventory already persists and synchronizes both auxiliary equipment positions. */
public final class BackGear {
    public static final EquipmentSlot PACK = EquipmentSlot.BODY;
    public static final EquipmentSlot WINGS = EquipmentSlot.SADDLE;
    public static final int PACK_SLOT = InventoryMenu.SHIELD_SLOT + 1;
    public static final int WINGS_SLOT = PACK_SLOT + 1;
    public static final int X = 77;
    public static final int Y = 8;

    private BackGear() {}

    public static boolean wings(ItemStack stack) {
        return stack.is(Items.ELYTRA) && stack.has(DataComponents.GLIDER);
    }

    public static EquipmentSlot destination(ItemStack stack) {
        if (stack.getItem() instanceof TieredBackpackItem) return PACK;
        return wings(stack) ? WINGS : null;
    }

    public static boolean accepts(Player player, EquipmentSlot slot, ItemStack stack) {
        if (slot == null || stack.isEmpty() || stack.getCount() != 1 || slot != destination(stack) || !player.canUseSlot(slot)) return false;
        if (slot == PACK) return true;
        var gear = stack.get(DataComponents.EQUIPPABLE);
        return gear != null && gear.slot() == EquipmentSlot.CHEST && gear.canBeEquippedBy(player.typeHolder());
    }

    /** Preserve all components and never displace gear supplied by another mod. */
    public static void migrate(Player player) {
        var old = player.getItemBySlot(EquipmentSlot.CHEST);
        var slot = destination(old);
        if (slot == null || !accepts(player, slot, old) || !player.getItemBySlot(slot).isEmpty()) return;
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        player.setItemSlot(slot, old);
        player.getInventory().setChanged();
    }

    public static void attach(InventoryMenu menu, Inventory inventory) {
        if (menu.getClass() != InventoryMenu.class || menu.slots.size() != PACK_SLOT) return;
        var access = (AbstractContainerMenuInvoker) menu;
        access.totem$addSlot(new GearSlot(inventory, PACK, Inventory.SLOT_BODY_ARMOR, Y, "backpack"));
        access.totem$addSlot(new GearSlot(inventory, WINGS, Inventory.SLOT_SADDLE, Y + 18, "elytra"));
    }

    public static final class GearSlot extends ArmorSlot {
        private final Player player;
        private final EquipmentSlot equipment;

        private GearSlot(Inventory inventory, EquipmentSlot equipment, int index, int y, String icon) {
            super(inventory, inventory.player, equipment, index, X, y,
                    Identifier.fromNamespaceAndPath("totem", "container/slot/" + icon));
            this.player = inventory.player;
            this.equipment = equipment;
        }

        @Override public boolean mayPlace(ItemStack item) {
            return accepts(player, equipment, item);
        }
    }

    /** Shift-click only handles the two new destinations and their removal. */
    public static ItemStack quickMove(InventoryMenu menu, Player player, int index) {
        var source = menu.getSlot(index);
        var stack = source.getItem();
        if (player.isSpectator() || !player.isAlive() || menu != player.inventoryMenu
                || stack.isEmpty() || !source.mayPickup(player)) return ItemStack.EMPTY;
        var original = stack.copy();
        if (source instanceof GearSlot) {
            if (!((AbstractContainerMenuInvoker) menu).totem$moveItemStackTo(stack, 9, 45, false)) return ItemStack.EMPTY;
        } else {
            var destination = menu.getSlot(destination(stack) == PACK ? PACK_SLOT : WINGS_SLOT);
            if (!destination.mayPlace(stack)) return ItemStack.EMPTY;
            if (destination.hasItem()) {
                // Keep vanilla main inventory ↔ hotbar movement without falling through to chest armor.
                var access = (AbstractContainerMenuInvoker) menu;
                if (!access.totem$moveItemStackTo(stack, index < 36 ? 36 : 9, index < 36 ? 45 : 36, false))
                    return ItemStack.EMPTY;
            } else {
                destination.setByPlayer(stack.split(1));
            }
        }
        if (stack.isEmpty()) source.setByPlayer(ItemStack.EMPTY, original);
        else source.setChanged();
        source.onTake(player, stack);
        return original;
    }
}
