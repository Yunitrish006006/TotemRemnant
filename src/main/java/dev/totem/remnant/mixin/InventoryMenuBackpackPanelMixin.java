package dev.totem.remnant.mixin;

import dev.totem.remnant.inventory.BackpackPanelAttachment;
import dev.totem.remnant.inventory.BackGear;
import net.minecraft.world.entity.player.Inventory;
import dev.totem.remnant.inventory.BackpackPanelMenuAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Native lifecycle adapter; all sidebar operations live in the shared attachment. */
@Mixin(InventoryMenu.class)
abstract class InventoryMenuBackpackPanelMixin implements BackpackPanelMenuAccess {
    @Unique private BackpackPanelAttachment totem$panelAttachment;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void totem$attachPanel(Inventory inventory, boolean active, Player owner, CallbackInfo callback) {
        BackGear.attach((InventoryMenu)(Object)this, inventory);
        if (totem$panelAttachment == null)
            totem$panelAttachment = BackpackPanelAttachment.attach((AbstractContainerMenu) (Object) this);
    }

    @Override public BackpackPanelAttachment totem$getBackpackPanelAttachment() { return totem$panelAttachment; }

    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void totem$quickMovePanel(Player player, int slotIndex, CallbackInfoReturnable<ItemStack> callback) {
        if (totem$panelAttachment == null) return;
        var menu = (InventoryMenu)(Object)this;
        if (slotIndex == BackGear.PACK_SLOT || slotIndex == BackGear.WINGS_SLOT
                || slotIndex >= 9 && slotIndex < 45 && BackGear.destination(menu.getSlot(slotIndex).getItem()) != null) {
            callback.setReturnValue(BackGear.quickMove(menu, player, slotIndex));
        } else if (totem$panelAttachment.contains(slotIndex))
            callback.setReturnValue(totem$panelAttachment.quickMove(player, slotIndex));
    }
}
