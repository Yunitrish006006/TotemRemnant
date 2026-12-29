package dev.totem.remnant.mixin.client;

import dev.totem.remnant.client.render.WornBackpackLayer;
import dev.totem.remnant.item.TieredBackpackItem;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.Avatar;
import dev.totem.remnant.inventory.BackGear;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
abstract class WornBackpackMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL"))
    private void remnant$extractPack(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        var wings = avatar.getItemBySlot(BackGear.WINGS);
        if (BackGear.wings(wings)) ((FabricRenderState) state).setData(WornBackpackLayer.WINGS, wings.copy());
        var pack = avatar.getItemBySlot(BackGear.PACK);
        if (!(pack.getItem() instanceof TieredBackpackItem)) return;
        var model = new ItemStackRenderState();
        Minecraft.getInstance().getItemModelResolver().updateForLiving(model, pack, ItemDisplayContext.NONE, avatar);
        ((FabricRenderState) state).setData(WornBackpackLayer.MODEL, model);
    }
}
