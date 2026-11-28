package com.jacobthomas.structureskyblock.client;

import com.jacobthomas.structureskyblock.entity.GliderCreeper;
import com.jacobthomas.structureskyblock.item.GliderItem;
import net.minecraft.client.renderer.entity.CreeperRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;

public final class GliderCreeperRenderer extends CreeperRenderer {
    public GliderCreeperRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.addLayer(new GliderCreeperCanopyLayer(this, context.getModelSet()));
    }

    @Override
    public void extractRenderState(Creeper entity, CreeperRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        boolean drifting = entity instanceof GliderCreeper && GliderItem.isDrifting(entity);
        ((GliderRiderState) state).structureskyblock$setGlider(
            drifting ? entity.getItemBySlot(EquipmentSlot.CHEST) : ItemStack.EMPTY);
    }
}
