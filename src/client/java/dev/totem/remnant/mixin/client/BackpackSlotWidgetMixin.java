package dev.totem.remnant.mixin.client;

import dev.totem.remnant.client.BackpackMouseActions;
import dev.totem.remnant.client.BackpackMouseActionsAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SlotWidget.class)
public abstract class BackpackSlotWidgetMixin {
    @Shadow public abstract Slot slot();

    @Unique private BackpackMouseActions remnant$actions() {
        if (!(Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> screen)
                || !(screen instanceof BackpackMouseActionsAccess access)
                || !screen.getMenu().slots.contains(slot())) return null;
        var actions = access.remnant$backpackMouseActions();
        return actions.matches(slot()) ? actions : null;
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void remnant$scroll(double x, double y, double horizontal, double vertical,
            CallbackInfoReturnable<Boolean> cir) {
        var actions = remnant$actions();
        if (actions != null && actions.onMouseScrolled(horizontal, vertical, slot().index, slot().getItem()))
            cir.setReturnValue(true);
    }

    @Inject(method = "clickSlot", at = @At("HEAD"))
    private void remnant$click(ContainerInput input, CallbackInfo ci) {
        var actions = remnant$actions();
        if (actions != null) actions.onSlotClicked(slot(), input);
    }

    @Inject(method = "onStopHovering", at = @At("HEAD"))
    private void remnant$stopHovering(CallbackInfo ci) {
        var actions = remnant$actions();
        if (actions != null) actions.onStopHovering(slot());
    }
}
