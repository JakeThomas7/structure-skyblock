package com.jacobthomas.structureskyblock.world;

import com.jacobthomas.structureskyblock.StructureSkyblock;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** One extra copy of the saved chest island per player, placed on their first login to this sky world. */
public final class PlayerChestIslands extends SavedData {
    private static final Codec<PlayerChestIslands> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).fieldOf("player_islands")
            .forGetter(data -> Map.copyOf(data.playerIslands))
    ).apply(instance, PlayerChestIslands::new));

    private static final SavedDataType<PlayerChestIslands> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath(StructureSkyblock.MODID, "player_chest_islands"),
        PlayerChestIslands::new,
        CODEC);

    private final Map<UUID, Integer> playerIslands;

    public PlayerChestIslands() {
        this(Map.of());
    }

    private PlayerChestIslands(Map<UUID, Integer> playerIslands) {
        this.playerIslands = new HashMap<>(playerIslands);
    }

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel overworld = player.level().getServer().overworld();
        if (!(overworld.getChunkSource().getGenerator() instanceof SkyChunkGenerator sky)
            || sky.kind() != SkyKind.OVERWORLD) return;

        PlayerChestIslands data = overworld.getDataStorage().computeIfAbsent(TYPE);
        if (data.playerIslands.containsKey(player.getUUID())) return;

        int index = data.playerIslands.size();
        BlockPos chestPos = chestPosition(index);
        StartingIsland.placeExtraChestIsland(overworld, chestPos);
        data.playerIslands.put(player.getUUID(), index);
        data.setDirty();
        StructureSkyblock.LOGGER.info("Placed chest island {} for {} at {}", index + 1,
            player.getGameProfile().name(), chestPos);
    }

    private static BlockPos chestPosition(int index) {
        int ring = 0;
        int remaining = index;
        while (remaining >= 8 * (ring + 1)) {
            remaining -= 8 * (ring + 1);
            ring++;
        }
        int count = 8 * (ring + 1);
        double angle = 2.0 * Math.PI * remaining / count;
        int radius = 16 + 12 * ring;
        return new BlockPos((int) Math.round(Math.sin(angle) * radius), 225,
            (int) Math.round(-Math.cos(angle) * radius));
    }
}
