package dev.totem.remnant.mixin.client;

import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Sets local visibility without invoking recipe-book settings or sending a packet. */
@Mixin(AbstractWidget.class)
public interface SidebarWidgetVisibilityAccessor {
    @Accessor("visible") void remnant$setLocalVisible(boolean value);
}
