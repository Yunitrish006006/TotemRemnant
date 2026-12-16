package dev.totem.remnant.client.screen;

import dev.totem.core.api.v1.client.observer.ObserverScreenSnapshot;
import dev.totem.remnant.mixin.client.*;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.ScrollableLayout;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.MerchantOffers;
import java.util.Map;

/** Bounded public native state; never captures anvil edit text or other unsent input. */
final class SidebarWorkstationState {
    private static final int MAX_OFFERS = 32;
    private static final double MAX_SCROLL = 65536;
    private SidebarWorkstationState() { }

    static void capture(AbstractContainerScreen<?> screen, Map<String,String> metadata) {
        if (screen instanceof SidebarStonecutterScreenAccessor state) {
            ScrollableLayout area = state.remnant$getRecipeArea();
            metadata.put("stonePixels26", Double.toString(scroll(area)));
            metadata.put("stoneScroll", Double.toString(scrollFraction(area)));
            metadata.put("stoneStart", Integer.toString((int)(scroll(area) / 18) * 4));
        }
        if (screen instanceof SidebarLoomScreenAccessor state) {
            ScrollableLayout area = state.remnant$getRecipeArea();
            metadata.put("loomPixels26", Double.toString(scroll(area)));
            metadata.put("loomScroll", Double.toString(scrollFraction(area)));
            metadata.put("loomStart", Integer.toString((int)(scroll(area) / 18)));
        }
        if (screen.getMenu() instanceof MerchantMenu menu && screen instanceof SidebarMerchantScreenAccessor state) {
            metadata.put("tradeSelected", Integer.toString(state.remnant$getSelectedOfferIndex()));
            metadata.put("tradeHasSelection26", Boolean.toString(state.remnant$hasSelectedTrade()));
            metadata.put("tradePixels26", Double.toString(scroll(state.remnant$getTradeArea())));
            metadata.put("tradeScroll", Integer.toString((int)(scroll(state.remnant$getTradeArea()) / 20)));
            metadata.put("tradeLevel", Integer.toString(menu.getTraderLevel()));
            metadata.put("tradeXp", Integer.toString(menu.getTraderXp()));
            metadata.put("tradeProgress", Boolean.toString(menu.showProgressBar()));
            metadata.put("tradeRestock", Boolean.toString(menu.canRestock()));
        }
    }

    static byte[] capturePayload(AbstractContainerScreen<?> screen) {
        if (!(screen.getMenu() instanceof MerchantMenu menu)) return new byte[0];
        if (menu.getOffers().size() > MAX_OFFERS) return null;
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(256, ObserverScreenSnapshot.MAX_OWNER_PAYLOAD),
                Minecraft.getInstance().level.registryAccess());
        try {
            buffer.writeVarInt(1); // Merchant variant payload format, within remnant_sidebar@1.
            MerchantOffers.STREAM_CODEC.encode(buffer, menu.getOffers());
            byte[] result = new byte[buffer.readableBytes()]; buffer.readBytes(result); return result;
        } catch (RuntimeException invalid) { return null; }
        finally { buffer.release(); }
    }

    static boolean applyPayload(AbstractContainerScreen<?> screen, ObserverScreenSnapshot snapshot) {
        byte[] payload = snapshot.ownerPayload();
        if (!(screen.getMenu() instanceof MerchantMenu menu)) return payload.length == 0;
        if (payload.length == 0) return false;
        var buffer = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(payload), Minecraft.getInstance().level.registryAccess());
        try {
            if (buffer.readVarInt() != 1) return false;
            int position = buffer.readerIndex(); int count = buffer.readVarInt();
            if (count < 0 || count > MAX_OFFERS) return false;
            buffer.readerIndex(position);
            MerchantOffers offers = MerchantOffers.STREAM_CODEC.decode(buffer);
            if (buffer.isReadable()) return false;
            menu.setOffers(offers);
            menu.setMerchantLevel(number(snapshot.metadata(), "tradeLevel", 5));
            menu.setXp(number(snapshot.metadata(), "tradeXp", Integer.MAX_VALUE));
            menu.setShowProgressBar(Boolean.parseBoolean(snapshot.metadata().get("tradeProgress")));
            menu.setCanRestock(Boolean.parseBoolean(snapshot.metadata().get("tradeRestock")));
            menu.setSelectionHint(number(snapshot.metadata(), "tradeSelected", Math.max(0, offers.size()-1)));
            return true;
        } catch (RuntimeException invalid) { return false; }
        finally { buffer.release(); }
    }

    static void apply(AbstractContainerScreen<?> screen, Map<String,String> metadata) {
        if (screen instanceof SidebarStonecutterScreenAccessor state) {
            ScrollableLayout area = state.remnant$getRecipeArea();
            setScroll(area, pixels(metadata, "stonePixels26", fraction(metadata, "stoneScroll") * maxScroll(area)));
        }
        if (screen instanceof SidebarLoomScreenAccessor state) {
            ScrollableLayout area = state.remnant$getRecipeArea();
            double amount = pixels(metadata, "loomPixels26", fraction(metadata, "loomScroll") * maxScroll(area));
            state.remnant$setPatternScrollAmount(amount);
            setScroll(area, amount);
        }
        if (screen.getMenu() instanceof MerchantMenu menu && screen instanceof SidebarMerchantScreenAccessor state) {
            state.remnant$setSelectedOfferIndex(number(metadata, "tradeSelected", Math.max(0,menu.getOffers().size()-1)));
            state.remnant$setHasSelectedTrade(Boolean.parseBoolean(metadata.getOrDefault("tradeHasSelection26", "true")));
            setScroll(state.remnant$getTradeArea(), pixels(metadata, "tradePixels26", number(metadata, "tradeScroll", 4096) * 20.0));
        }
    }

    private static double scroll(ScrollableLayout area) {
        if (area == null) return 0;
        double value = area.getScrollAmount();
        return Double.isFinite(value) ? Math.clamp(value, 0, MAX_SCROLL) : 0;
    }
    private static int maxScroll(ScrollableLayout area) {
        if (area == null) return 0;
        int[] max = {0};
        area.visitChildren(child -> {
            if (child instanceof AbstractScrollArea scrollArea) max[0] = scrollArea.maxScrollAmount();
        });
        return Math.clamp(max[0], 0, (int)MAX_SCROLL);
    }
    private static double scrollFraction(ScrollableLayout area) {
        int max = maxScroll(area);
        return max == 0 ? 0 : Math.clamp(scroll(area) / max, 0, 1);
    }
    private static void setScroll(ScrollableLayout area, double amount) {
        if (area != null) area.setScrollAmount(amount);
    }
    private static double pixels(Map<String,String> metadata, String key, double fallback) {
        try {
            double value = Double.parseDouble(metadata.getOrDefault(key, Double.toString(fallback)));
            return Double.isFinite(value) ? Math.clamp(value, 0, MAX_SCROLL) : 0;
        } catch (NumberFormatException invalid) { return 0; }
    }

    private static int number(Map<String,String> metadata, String key, int maximum) {
        try { return Math.clamp(Integer.parseInt(metadata.getOrDefault(key,"0")),0,maximum); }
        catch (NumberFormatException invalid) { return 0; }
    }
    private static float fraction(Map<String,String> metadata, String key) {
        try { float value=Float.parseFloat(metadata.getOrDefault(key,"0")); return Float.isFinite(value)?Math.clamp(value,0,1):0; }
        catch (NumberFormatException invalid) { return 0; }
    }
}
