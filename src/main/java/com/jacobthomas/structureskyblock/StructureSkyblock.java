package com.jacobthomas.structureskyblock;

import com.jacobthomas.structureskyblock.entity.ModEntities;
import com.jacobthomas.structureskyblock.entity.GliderMobSpawner;
import com.jacobthomas.structureskyblock.entity.FleetFriendlyFire;
import com.jacobthomas.structureskyblock.entity.GliderMobLoot;
import com.jacobthomas.structureskyblock.item.EmberPuffItem;
import com.jacobthomas.structureskyblock.item.GliderItem;
import com.jacobthomas.structureskyblock.item.ModItems;
import com.jacobthomas.structureskyblock.item.RedstoneBottleItem;
import com.jacobthomas.structureskyblock.item.VoidTotemItem;
import com.jacobthomas.structureskyblock.world.SkyChunkGenerator;
import com.jacobthomas.structureskyblock.world.SkyKind;
import com.jacobthomas.structureskyblock.world.SpawnPad;
import com.jacobthomas.structureskyblock.world.PlayerChestIslands;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.storage.LevelData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(StructureSkyblock.MODID)
public final class StructureSkyblock {
    public static final String MODID = "structureskyblock";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> GENERATORS =
        DeferredRegister.create(Registries.CHUNK_GENERATOR, MODID);

    static {
        GENERATORS.register("sky", () -> SkyChunkGenerator.CODEC);
    }

    public StructureSkyblock(IEventBus modBus) {
        GENERATORS.register(modBus);
        ModEntities.ENTITY_TYPES.register(modBus);
        modBus.addListener(ModEntities::onAttributes);
        ModItems.ITEMS.register(modBus);
        ModItems.CREATIVE_TABS.register(modBus);
        NeoForge.EVENT_BUS.addListener(GliderItem::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(GliderItem::onLetGoTick);
        NeoForge.EVENT_BUS.addListener(EmberPuffItem::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(RedstoneBottleItem::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(VoidTotemItem::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(VoidTotemItem::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(VoidTotemItem::onEntityTick);
        NeoForge.EVENT_BUS.addListener(GliderMobSpawner::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(FleetFriendlyFire::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(FleetFriendlyFire::onExplosionKnockback);
        NeoForge.EVENT_BUS.addListener(GliderMobLoot::onDrops);
        NeoForge.EVENT_BUS.addListener(ModCommands::register);
        NeoForge.EVENT_BUS.addListener(StructureSkyblock::onServerStarted);
        NeoForge.EVENT_BUS.addListener(PlayerChestIslands::onLogin);
    }

    /** Death without a bed should return to clear ground on the starting island. */
    private static void onServerStarted(ServerStartedEvent event) {
        ServerLevel level = event.getServer().overworld();
        if (!(level.getChunkSource().getGenerator() instanceof SkyChunkGenerator sky) || sky.kind() != SkyKind.OVERWORLD) return;
        BlockPos currentSpawn = level.getRespawnData().pos();
        if (!currentSpawn.equals(BlockPos.ZERO) && !currentSpawn.equals(new BlockPos(0, SpawnPad.OVERWORLD_Y + 1, 0))) return;
        level.setRespawnData(LevelData.RespawnData.of(Level.OVERWORLD, SpawnPad.OVERWORLD_SPAWN, 0.0F, 0.0F));
    }
}
