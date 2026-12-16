package dev.totem.remnant.mixin.client;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.totem.remnant.client.screen.SidebarProjection;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
@Mixin(InventoryScreen.class)
abstract class SidebarInventoryRenderMixin {
    @WrapOperation(method = "containerTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;hasInfiniteMaterials()Z"))
    private boolean remnant$keepNativeInventory(LocalPlayer player, Operation<Boolean> original) {
        return !((Object)this instanceof SidebarProjection) && original.call(player);
    }
    @ModifyArg(method = "extractBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/social/EntityPortraitWidget;extractEntityInInventoryFollowsMouse(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIIFFLnet/minecraft/world/entity/Entity;)V"), index = 7)
    private Entity remnant$targetAvatar(Entity original) {
        return (Object)this instanceof SidebarProjection projection ? projection.remnant$target() : original;
    }
}
