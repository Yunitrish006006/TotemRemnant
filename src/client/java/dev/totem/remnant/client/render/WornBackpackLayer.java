package dev.totem.remnant.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Attach the same physical model to the torso so it follows swimming and crouching. */
public final class WornBackpackLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    public static final RenderStateDataKey<ItemStackRenderState> MODEL = RenderStateDataKey.create();
    public static final RenderStateDataKey<net.minecraft.world.item.ItemStack> WINGS = RenderStateDataKey.create();

    private WornBackpackLayer(AvatarRenderer<?> renderer) { super(renderer); }

    public static void register() {
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, layers, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) layers.register(new WornBackpackLayer(avatar));
        });
    }

    @Override public void submit(PoseStack pose, SubmitNodeCollector collector, int light,
                                 AvatarRenderState state, float yaw, float pitch) {
        var pack = ((FabricRenderState) state).getData(MODEL);
        if (pack == null || state.isInvisible || state.isSpectator) return;
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        pose.translate(0, 0.375f, ((FabricRenderState) state).getData(WINGS) == null ? 0.40f : 0.51f);
        pose.scale(-0.74f, -0.74f, 0.74f);
        pack.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
    }
}
