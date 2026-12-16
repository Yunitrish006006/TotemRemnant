package dev.totem.remnant.mixin.client;
import net.minecraft.client.gui.screens.inventory.LoomScreen;
import net.minecraft.client.gui.components.ScrollableLayout;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
@Mixin(LoomScreen.class)
public interface SidebarLoomScreenAccessor {
    @Accessor("recipeArea") ScrollableLayout remnant$getRecipeArea();
    @Accessor("patternScrollAmount") void remnant$setPatternScrollAmount(double value);
    @Accessor("bannerStack") void remnant$setBannerStack(ItemStack value);
    @Accessor("dyeStack") void remnant$setDyeStack(ItemStack value);
    @Accessor("patternStack") void remnant$setPatternStack(ItemStack value);
    @Invoker("containerChanged") void remnant$containerChanged();
}
