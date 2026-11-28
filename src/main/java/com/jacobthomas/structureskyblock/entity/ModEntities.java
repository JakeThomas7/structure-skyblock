package com.jacobthomas.structureskyblock.entity;

import com.jacobthomas.structureskyblock.StructureSkyblock;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister.Entities ENTITY_TYPES = DeferredRegister.createEntities(StructureSkyblock.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<GliderSkeleton>> GLIDER_SKELETON = ENTITY_TYPES.registerEntityType(
        "glider_skeleton", GliderSkeleton::new, MobCategory.MONSTER,
        builder -> builder.sized(0.6F, 1.99F).eyeHeight(1.74F).ridingOffset(-0.7F).clientTrackingRange(10).notInPeaceful());

    public static final DeferredHolder<EntityType<?>, EntityType<GliderZombie>> GLIDER_ZOMBIE = ENTITY_TYPES.registerEntityType(
        "glider_zombie", GliderZombie::new, MobCategory.MONSTER,
        builder -> builder.sized(0.6F, 1.95F).eyeHeight(1.74F).ridingOffset(-0.7F).clientTrackingRange(10).notInPeaceful());

    public static final DeferredHolder<EntityType<?>, EntityType<GliderCreeper>> GLIDER_CREEPER = ENTITY_TYPES.registerEntityType(
        "glider_creeper", GliderCreeper::new, MobCategory.MONSTER,
        builder -> builder.sized(0.6F, 1.7F).eyeHeight(1.4F).clientTrackingRange(10).notInPeaceful());

    public static final DeferredHolder<EntityType<?>, EntityType<GliderHunter>> GLIDER_HUNTER = ENTITY_TYPES.registerEntityType(
        "glider_hunter", GliderHunter::new, MobCategory.MONSTER,
        builder -> builder.sized(0.7F, 2.4F).eyeHeight(2.1F).clientTrackingRange(10).notInPeaceful());

    public static final DeferredHolder<EntityType<?>, EntityType<GliderBreakerBolt>> GLIDER_BREAKER_BOLT = ENTITY_TYPES.registerEntityType(
        "glider_breaker_bolt", GliderBreakerBolt::new, MobCategory.MISC,
        builder -> builder.sized(0.5F, 0.5F).clientTrackingRange(4).updateInterval(1).noSummon());

    public static final DeferredHolder<EntityType<?>, EntityType<ThrownEmberBomb>> THROWN_EMBER_BOMB = ENTITY_TYPES.registerEntityType(
        "thrown_ember_bomb", ThrownEmberBomb::new, MobCategory.MISC,
        builder -> builder.sized(0.25F, 0.25F).clientTrackingRange(4).updateInterval(10));

    public static final DeferredHolder<EntityType<?>, EntityType<SeekingEmberPuffBomb>> SEEKING_EMBER_PUFF_BOMB = ENTITY_TYPES.registerEntityType(
        "seeking_ember_puff_bomb", SeekingEmberPuffBomb::new, MobCategory.MISC,
        builder -> builder.sized(0.4F, 0.4F).clientTrackingRange(8).updateInterval(1).noSummon());

    private ModEntities() {}

    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(GLIDER_SKELETON.get(), GliderSkeleton.createAttributes().build());
        event.put(GLIDER_ZOMBIE.get(), GliderZombie.createAttributes().build());
        event.put(GLIDER_CREEPER.get(), GliderCreeper.createAttributes().build());
        event.put(GLIDER_HUNTER.get(), GliderHunter.createAttributes().build());
    }
}
