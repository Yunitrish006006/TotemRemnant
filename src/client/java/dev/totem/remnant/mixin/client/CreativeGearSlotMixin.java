package dev.totem.remnant.mixin.client;

import dev.totem.remnant.inventory.BackGear;
import dev.totem.remnant.inventory.BackpackPanelSlot;
import dev.totem.remnant.inventory.MutableSlotPosition;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla wraps every appended slot at a hotbar coordinate in the creative inventory tab. */
@Mixin(targets = "net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen$SlotWrapper")
abstract class CreativeGearSlotMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void remnant$placeGear(Slot slot, int index, int x, int y, CallbackInfo ci) {
        var wrapper = (MutableSlotPosition) this;
        if (slot instanceof BackGear.GearSlot)
            wrapper.totem$setPosition(134, index == BackGear.PACK_SLOT ? 10 : 28);
        else if (slot instanceof BackpackPanelSlot)
            wrapper.totem$setPosition(-10000, -10000);
    }
}
