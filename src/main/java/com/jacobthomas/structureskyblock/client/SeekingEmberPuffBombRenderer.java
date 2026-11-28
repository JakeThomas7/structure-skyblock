package com.jacobthomas.structureskyblock.client;

import com.jacobthomas.structureskyblock.entity.SeekingEmberPuffBomb;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ThrownItemRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;

/** Presents the 2D bomb sprite with the same camera-facing pose as a fired firework. */
public final class SeekingEmberPuffBombRenderer extends EntityRenderer<SeekingEmberPuffBomb, ThrownItemRenderState> {
    private final ItemModelResolver itemModelResolver;

    public SeekingEmberPuffBombRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemModelResolver = context.getItemModelResolver();
    }

    @Override
    public ThrownItemRenderState createRenderState() {
        return new ThrownItemRenderState();
    }

    @Override
    public void extractRenderState(SeekingEmberPuffBomb bomb, ThrownItemRenderState state, float partialTick) {
        super.extractRenderState(bomb, state, partialTick);
        this.itemModelResolver.updateForNonLiving(state.item, bomb.getItem(), ItemDisplayContext.GROUND, bomb);
    }

    @Override
    public void submit(ThrownItemRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
        CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.rotate(camera.orientation);
        poseStack.rotateDegrees(Axis.ZP, 180.0F);
        poseStack.rotateDegrees(Axis.YP, 180.0F);
        poseStack.rotateDegrees(Axis.XP, 90.0F);
        state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
