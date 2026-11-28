package com.jacobthomas.structureskyblock.world;

import com.jacobthomas.structureskyblock.StructureSkyblock;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * World settings for Structure Sky raiders: challenge mode, portal garrisons, and the shared fleet wave clock.
 */
public final class SkyRaidData extends SavedData {
    public static final Codec<SkyRaidData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.BOOL.fieldOf("challenge").forGetter(data -> data.challenge),
        BlockPos.CODEC.listOf().fieldOf("garrisoned_portals").forGetter(data -> List.copyOf(data.garrisonedPortals)),
        Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).optionalFieldOf("fleet_waves", Map.of()).forGetter(data -> Map.of()),
        Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG).optionalFieldOf("next_fleet_ticks", Map.of()).forGetter(data -> Map.of()),
        BlockPos.CODEC.listOf().optionalFieldOf("corrected_portals", List.of()).forGetter(data -> List.copyOf(data.correctedPortals)),
        Codec.INT.optionalFieldOf("fleet_wave", 0).forGetter(data -> data.fleetWave),
        Codec.LONG.optionalFieldOf("next_fleet_tick", -1L).forGetter(data -> data.nextFleetTick),
        Codec.INT.optionalFieldOf("fleet_timing_version", 0).forGetter(data -> 1)
    ).apply(instance, SkyRaidData::new));

    public static final SavedDataType<SkyRaidData> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath(StructureSkyblock.MODID, "raid"),
        SkyRaidData::new,
        CODEC);

    private boolean challenge;
    private final Set<BlockPos> garrisonedPortals;
    private final Set<BlockPos> correctedPortals;
    private int fleetWave;
    private long nextFleetTick;

    public SkyRaidData() {
        this(true, List.of(), Map.of(), Map.of(), List.of(), 0, -1L, 1);
    }

    private SkyRaidData(boolean challenge, List<BlockPos> garrisonedPortals, Map<UUID, Integer> fleetWaves,
        Map<UUID, Long> nextFleetTicks, List<BlockPos> correctedPortals, int fleetWave, long nextFleetTick,
        int fleetTimingVersion) {
        this.challenge = challenge;
        this.garrisonedPortals = new HashSet<>(garrisonedPortals);
        this.correctedPortals = new HashSet<>(correctedPortals);
        this.fleetWave = Math.max(fleetWave, fleetWaves.values().stream().mapToInt(Integer::intValue).max().orElse(0));
        this.nextFleetTick = nextFleetTick >= 0 ? nextFleetTick
            : nextFleetTicks.values().stream().mapToLong(Long::longValue).min().orElse(-1L);
        if (fleetTimingVersion == 0 && this.nextFleetTick >= 0) {
            // Keep the old timer's start time, then apply the new first delay or fixed interval.
            long oldStart = this.nextFleetTick <= 52_800
                ? Math.max(0, Math.round((this.nextFleetTick - 6_000) * 40.0 / 39.0))
                : this.nextFleetTick - 4_800;
            this.nextFleetTick = oldStart + (this.fleetWave == 0 ? 12_000 : 6_000);
            this.setDirty();
        }
    }

    public static SkyRaidData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean isChallenge() {
        return this.challenge;
    }

    public void setChallenge(boolean challenge) {
        if (this.challenge == challenge) return;
        this.challenge = challenge;
        this.setDirty();
    }

    public boolean isPortalGarrisoned(BlockPos portalCenter) {
        return this.garrisonedPortals.contains(portalCenter.immutable());
    }

    public void markPortalGarrisoned(BlockPos portalCenter) {
        if (this.garrisonedPortals.add(portalCenter.immutable())) this.setDirty();
        markPortalGarrisonCorrected(portalCenter);
    }

    public boolean isPortalGarrisonCorrected(BlockPos portalCenter) {
        return this.correctedPortals.contains(portalCenter);
    }

    public void markPortalGarrisonCorrected(BlockPos portalCenter) {
        if (this.correctedPortals.add(portalCenter.immutable())) this.setDirty();
    }

    /** Wave number the server is about to receive (1-based). Advances after a successful spawn. */
    public int nextWaveNumber() {
        return this.fleetWave + 1;
    }

    /** Ambient raiders use only tiers from a fleet that has already arrived. */
    public int currentWaveNumber() {
        return Math.max(1, this.fleetWave);
    }

    public long nextFleetTick() {
        return this.nextFleetTick;
    }

    public boolean hasFleetSchedule() {
        return this.nextFleetTick >= 0;
    }

    public void scheduleFirstFleet(long atTick) {
        if (hasFleetSchedule()) return;
        this.nextFleetTick = atTick;
        this.setDirty();
    }

    public void recordFleetSpawn(int waveNumber, long nextAtTick) {
        this.fleetWave = waveNumber;
        this.nextFleetTick = nextAtTick;
        this.setDirty();
    }
}
