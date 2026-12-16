package dev.totem.remnant.mixin.client;
import net.minecraft.client.gui.screens.inventory.StonecutterScreen;
import net.minecraft.client.gui.components.ScrollableLayout;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
@Mixin(StonecutterScreen.class)
public interface SidebarStonecutterScreenAccessor {
    @Accessor("recipeArea") ScrollableLayout remnant$getRecipeArea();
    @Invoker("initButtons") void remnant$initButtons();
}
