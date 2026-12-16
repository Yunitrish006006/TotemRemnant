package dev.totem.remnant.mixin.client;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.gui.components.ScrollableLayout;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(MerchantScreen.class)
public interface SidebarMerchantScreenAccessor {
    @Accessor("selectedOfferIndex") int remnant$getSelectedOfferIndex();
    @Accessor("selectedOfferIndex") void remnant$setSelectedOfferIndex(int value);
    @Accessor("hasSelectedTrade") boolean remnant$hasSelectedTrade();
    @Accessor("hasSelectedTrade") void remnant$setHasSelectedTrade(boolean value);
    @Accessor("tradeArea") ScrollableLayout remnant$getTradeArea();
}
