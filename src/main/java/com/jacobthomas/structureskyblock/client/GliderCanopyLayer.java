package com.jacobthomas.structureskyblock.client;

import com.jacobthomas.structureskyblock.StructureSkyblock;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Draws the canopy of whatever glider the entity is drifting on, textured per glider. */
public final class GliderCanopyLayer<S extends HumanoidRenderState, M extends EntityModel<? super S>> extends RenderLayer<S, M> {
    private final GliderCanopyModel model;

    public GliderCanopyLayer(RenderLayerParent<S, M> renderer, EntityModelSet models) {
        super(renderer);
        this.model = new GliderCanopyModel(models.bakeLayer(GliderCanopyModel.LAYER));
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords, S state, float yRot, float xRot) {
        ItemStack glider = ((GliderRiderState) state).structureskyblock$glider();
        if (glider.isEmpty()) return;
        Identifier id = BuiltInRegistries.ITEM.getKey(glider.getItem());
        Identifier texture = Identifier.fromNamespaceAndPath(StructureSkyblock.MODID, "textures/entity/glider/" + id.getPath() + ".png");
        coloredCutoutModelCopyLayerRender(this.model, texture, poseStack, submitNodeCollector, lightCoords, state, -1, 1);
    }
}
