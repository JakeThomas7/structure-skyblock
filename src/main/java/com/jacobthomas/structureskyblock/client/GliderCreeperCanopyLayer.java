package com.jacobthomas.structureskyblock.client;

import com.jacobthomas.structureskyblock.StructureSkyblock;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.monster.creeper.CreeperModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Canopy over a glider creeper, using the same textures as humanoid raiders with creeper-tuned line anchors. */
public final class GliderCreeperCanopyLayer extends RenderLayer<CreeperRenderState, CreeperModel> {
    private final GliderCanopyModel model;

    public GliderCreeperCanopyLayer(RenderLayerParent<CreeperRenderState, CreeperModel> renderer, EntityModelSet models) {
        super(renderer);
        this.model = new GliderCanopyModel(models.bakeLayer(GliderCanopyModel.CREEPER_LAYER));
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords, CreeperRenderState state,
        float yRot, float xRot) {
        ItemStack glider = ((GliderRiderState) state).structureskyblock$glider();
        if (glider.isEmpty()) return;
        Identifier id = BuiltInRegistries.ITEM.getKey(glider.getItem());
        Identifier texture = Identifier.fromNamespaceAndPath(StructureSkyblock.MODID, "textures/entity/glider/" + id.getPath() + ".png");
        coloredCutoutModelCopyLayerRender(this.model, texture, poseStack, submitNodeCollector, lightCoords, state, -1, 1);
    }
}
