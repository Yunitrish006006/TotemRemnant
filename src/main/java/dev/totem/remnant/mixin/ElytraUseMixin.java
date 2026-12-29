package dev.totem.remnant.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.totem.remnant.inventory.BackGear;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Equippable.class)
abstract class ElytraUseMixin {
    // Vanilla clears the stack before its final slot lookup. Decide once per invocation.
    @Inject(method = "swapWithEquipmentSlot", at = @At("HEAD"))
    private void remnant$rememberWings(ItemStack stack, Player player, CallbackInfoReturnable<InteractionResult> result,
                                       @Share("wings") LocalBooleanRef wings) {
        wings.set(BackGear.wings(stack));
    }

    /** Keep the vanilla right-click swap, curse and creative checks, including both hands. */
    @ModifyExpressionValue(method = "swapWithEquipmentSlot", at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/item/equipment/Equippable;slot:Lnet/minecraft/world/entity/EquipmentSlot;"))
    private EquipmentSlot remnant$equipWings(EquipmentSlot original, @Share("wings") LocalBooleanRef wings) {
        return original == EquipmentSlot.CHEST && wings.get() ? BackGear.WINGS : original;
    }
}
