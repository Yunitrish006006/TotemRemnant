package dev.totem.remnant.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.totem.remnant.inventory.BackGear;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class PlayerGlidingMixin {
    // Only translate the eligibility check. Vanilla still damages the actual equipped wings.
    @WrapOperation(method = {"canGlide", "lambda$updateFallFlying$0"}, require = 2, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;canGlideUsing(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/EquipmentSlot;)Z"))
    private boolean remnant$glide(ItemStack item, EquipmentSlot slot, Operation<Boolean> vanilla) {
        if ((Object)this instanceof Player && slot == BackGear.WINGS && BackGear.wings(item))
            return vanilla.call(item, EquipmentSlot.CHEST);
        return vanilla.call(item, slot);
    }

    // EquipDispenseBehavior checks the component slot and then asks the player for the target.
    @ModifyExpressionValue(method = {"canEquipWithDispenser", "getEquipmentSlotForItem"}, require = 3,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/equipment/Equippable;slot()Lnet/minecraft/world/entity/EquipmentSlot;"))
    private EquipmentSlot remnant$wingsDestination(EquipmentSlot slot, ItemStack stack) {
        return (Object)this instanceof Player && slot == EquipmentSlot.CHEST && BackGear.wings(stack)
                ? BackGear.WINGS : slot;
    }

    @Inject(method = "isEquippableInSlot", at = @At("HEAD"), cancellable = true)
    private void remnant$dedicatedGear(ItemStack item, EquipmentSlot slot, CallbackInfoReturnable<Boolean> result) {
        if ((Object)this instanceof Player player && (slot == BackGear.PACK || slot == BackGear.WINGS
                || slot == EquipmentSlot.CHEST && BackGear.destination(item) != null))
            result.setReturnValue(BackGear.accepts(player, slot, item));
    }
}
