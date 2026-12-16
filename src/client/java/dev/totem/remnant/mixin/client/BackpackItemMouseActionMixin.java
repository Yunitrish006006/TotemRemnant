package dev.totem.remnant.mixin.client;

import dev.totem.remnant.client.BackpackMouseActions;
import dev.totem.remnant.client.BackpackMouseActionsAccess;
import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.List;

@Mixin(AbstractContainerScreen.class)
public abstract class BackpackItemMouseActionMixin implements BackpackMouseActionsAccess {
    @Shadow @Final private List<SlotGroup> slotGroups;
    @Unique private BackpackMouseActions remnant$mouseActions;

    @Override public BackpackMouseActions remnant$backpackMouseActions() {
        if (remnant$mouseActions == null) remnant$mouseActions = new BackpackMouseActions((AbstractContainerScreen<?>) (Object) this);
        return remnant$mouseActions;
    }

    @Unique private net.minecraft.world.inventory.Slot remnant$slotAt(double x, double y) {
        for (var group : slotGroups) for (var widget : group.children()) {
            if (widget.isActive() && widget.isMouseOver(x, y)) return widget.slot();
        }
        return null;
    }
    @com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod(method = "mouseClicked")
    private boolean totem$sortAtClick(net.minecraft.client.input.MouseButtonEvent event, boolean doubled,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<Boolean> original) {
        var screen = (AbstractContainerScreen<?>) (Object) this;
        return dev.totem.remnant.client.integration.RemnantSortClientProvider.withClick(screen, event, () -> {
            // VanillaTweaks still owns its configurable binding; its provider receives this event's position.
            if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_MIDDLE
                    && !net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("totem-vanilla-tweaks")
                    && new dev.totem.remnant.client.integration.RemnantSortClientProvider().apply(
                            screen, remnant$slotAt(event.x(), event.y()), event.x(), event.y())) return true;
            return original.call(event, doubled);
        });
    }
}
