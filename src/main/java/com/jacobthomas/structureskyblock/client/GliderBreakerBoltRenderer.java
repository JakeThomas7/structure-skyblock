package com.jacobthomas.structureskyblock.client;

import com.jacobthomas.structureskyblock.entity.GliderBreakerBolt;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.TippableArrowRenderer;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.resources.Identifier;

/** A physical arrow model; its ember and smoke trail is emitted by the projectile. */
public final class GliderBreakerBoltRenderer extends ArrowRenderer<GliderBreakerBolt, ArrowRenderState> {
    public GliderBreakerBoltRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ArrowRenderState createRenderState() {
        return new ArrowRenderState();
    }

    @Override
    protected Identifier getTextureLocation(ArrowRenderState state) {
        return TippableArrowRenderer.NORMAL_ARROW_LOCATION;
    }
}
