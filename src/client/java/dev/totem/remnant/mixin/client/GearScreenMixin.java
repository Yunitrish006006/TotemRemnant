package dev.totem.remnant.mixin.client;

import dev.totem.remnant.inventory.BackGear;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({InventoryScreen.class, CreativeModeInventoryScreen.class})
abstract class GearScreenMixin extends AbstractContainerScreen<AbstractContainerMenu> {
    private GearScreenMixin(AbstractContainerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Inject(method = "extractBackground", at = @At("TAIL"))
    private void remnant$gearFrames(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        boolean creative = (Object)this instanceof CreativeModeInventoryScreen;
        if (creative && !((CreativeModeInventoryScreen)(Object)this).isInventoryOpen()) return;
        if (!creative && (menu.slots.size() <= BackGear.WINGS_SLOT
                || !(menu.getSlot(BackGear.PACK_SLOT) instanceof BackGear.GearSlot))) return;
        int x = leftPos + (creative ? 134 : BackGear.X) - 1;
        int y = topPos + (creative ? 10 : BackGear.Y) - 1;
        for (int i = 0; i < 2; i++) {
            graphics.blitSprite(GuiPipeline.TEXTURED, Identifier.withDefaultNamespace("container/slot"),
                    x, y + i * 18, 18, 18);
        }
    }
}
