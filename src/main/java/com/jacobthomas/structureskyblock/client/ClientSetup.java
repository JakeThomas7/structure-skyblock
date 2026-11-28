package com.jacobthomas.structureskyblock.client;

import com.jacobthomas.structureskyblock.StructureSkyblock;
import com.jacobthomas.structureskyblock.entity.ModEntities;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.SkeletonRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.WitherSkeletonRenderer;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterSelectItemModelPropertyEvent;
import org.jspecify.annotations.Nullable;

@EventBusSubscriber(modid = StructureSkyblock.MODID, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.GLIDER_SKELETON.get(), SkeletonRenderer::new);
        event.registerEntityRenderer(ModEntities.GLIDER_ZOMBIE.get(), ZombieRenderer::new);
        event.registerEntityRenderer(ModEntities.GLIDER_CREEPER.get(), GliderCreeperRenderer::new);
        event.registerEntityRenderer(ModEntities.GLIDER_HUNTER.get(), WitherSkeletonRenderer::new);
        event.registerEntityRenderer(ModEntities.GLIDER_BREAKER_BOLT.get(), GliderBreakerBoltRenderer::new);
        event.registerEntityRenderer(ModEntities.THROWN_EMBER_BOMB.get(), ThrownItemRenderer::new);
        event.registerEntityRenderer(ModEntities.SEEKING_EMBER_PUFF_BOMB.get(), SeekingEmberPuffBombRenderer::new);
    }

    @SubscribeEvent
    public static void onRegisterSelectItemModelProperties(RegisterSelectItemModelPropertyEvent event) {
        event.register(Identifier.fromNamespaceAndPath(StructureSkyblock.MODID, "glider_breaker_charge"),
            GliderBreakerChargeProperty.TYPE);
    }

    @SubscribeEvent
    public static void onRegisterLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(GliderCanopyModel.LAYER, GliderCanopyModel::createLayer);
        event.registerLayerDefinition(GliderCanopyModel.CREEPER_LAYER, GliderCanopyModel::createCreeperLayer);
    }

    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            addCanopy(event.getPlayerRenderer(skin), event);
            addCanopy(event.getMannequinRenderer(skin), event);
        }
        SkeletonRenderer skeleton = event.getRenderer(ModEntities.GLIDER_SKELETON.get());
        addCanopy(skeleton, event);
        WitherSkeletonRenderer hunter = event.getRenderer(ModEntities.GLIDER_HUNTER.get());
        addCanopy(hunter, event);
        ZombieRenderer zombie = event.getRenderer(ModEntities.GLIDER_ZOMBIE.get());
        addCanopy(zombie, event);
    }

    private static <S extends HumanoidRenderState, M extends EntityModel<? super S>> void addCanopy(
        @Nullable LivingEntityRenderer<?, S, M> renderer, EntityRenderersEvent.AddLayers event) {
        if (renderer != null) renderer.addLayer(new GliderCanopyLayer<>(renderer, event.getEntityModels()));
    }
}
