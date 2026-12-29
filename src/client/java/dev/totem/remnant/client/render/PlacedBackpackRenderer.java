package dev.totem.remnant.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.totem.remnant.block.BackpackBlock;
import dev.totem.remnant.block.PlacedBackpack;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Registry;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

public final class PlacedBackpackRenderer implements BlockEntityRenderer<PlacedBackpack, PlacedBackpackRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        private final ItemStackRenderState model = new ItemStackRenderState();
        private float rotation;
    }
    private final ItemModelResolver models;

    private PlacedBackpackRenderer(BlockEntityRendererProvider.Context context) {
        models = context.itemModelResolver();
    }

    public static void register() {
        BlockEntityRendererProvider<PlacedBackpack, State> factory = PlacedBackpackRenderer::new;
        Registry.register(BuiltInClientRegistries.BLOCK_ENTITY_RENDERER, BackpackBlock.ID, factory);
    }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(PlacedBackpack block, State state, float tick, Vec3 camera,
                                              ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(block, state, tick, camera, overlay);
        state.rotation = -block.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot();
        models.updateForTopItem(state.model, block.stack(), ItemDisplayContext.NONE, block.getLevel(), null, 0);
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.5, 0.46, 0.5);
        pose.rotateDegrees(Axis.YP, state.rotation);
        state.model.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
