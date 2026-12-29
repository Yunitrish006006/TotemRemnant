package dev.totem.remnant.client;

import dev.totem.remnant.client.manual.RemnantManualRecipeCache;
import dev.totem.remnant.client.manual.RemnantManualPageOverlay;
import dev.totem.remnant.client.render.BackpackBadgeModel;
import dev.totem.remnant.network.RemnantRulesPayload;
import dev.totem.remnant.registry.RemnantGameRules;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Registers the custom backpack screen used by the extended menu type. */
public final class TotemRemnantClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        dev.totem.remnant.client.render.BackpackAccentTint.register();
        dev.totem.remnant.client.render.WornBackpackLayer.register();
        dev.totem.remnant.client.render.PlacedBackpackRenderer.register();
        BackpackBadgeModel.register();
        UpgradeHints.register();
        net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback.EVENT.register(component ->
                component instanceof dev.totem.remnant.item.BackpackTooltip backpack
                        ? new ClientBackpackTooltip(backpack) : null);
        RemnantManualRecipeCache.register();
        RemnantManualPageOverlay.register();
        ClientPlayNetworking.registerGlobalReceiver(
                RemnantRulesPayload.TYPE,
                (payload, context) -> RemnantGameRules.updateClientRules(
                        payload.generateDeathBackpacks(),
                        payload.deathBackpackOwnerPickupOnly(),
                        payload.preventPortableContainerNesting())
        );
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                RemnantGameRules.resetClientRules());
    }
}
