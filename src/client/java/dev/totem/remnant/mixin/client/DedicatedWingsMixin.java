package dev.totem.remnant.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.totem.remnant.client.render.WornBackpackLayer;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(WingsLayer.class)
abstract class DedicatedWingsMixin {
    /** Let the native wing layer keep skin, cape, foil, lighting and flight animation. */
    @ModifyExpressionValue(method = "submit", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;chestEquipment:Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack remnant$renderWings(ItemStack chest,
            @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) HumanoidRenderState state) {
        var wings = ((FabricRenderState) state).getData(WornBackpackLayer.WINGS);
        return wings == null ? chest : wings;
    }
}
