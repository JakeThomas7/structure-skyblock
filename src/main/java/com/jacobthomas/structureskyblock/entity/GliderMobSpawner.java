package com.jacobthomas.structureskyblock.entity;

import com.jacobthomas.structureskyblock.world.SkyChunkGenerator;
import com.jacobthomas.structureskyblock.world.SkyKind;
import com.jacobthomas.structureskyblock.world.SkyLayout;
import com.jacobthomas.structureskyblock.world.SkyRaidData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.structures.StrongholdPieces;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Glider raiders are not natural spawns. Ambient rolls and challenge fleets share this tick. Both modes also station a
 * one-time garrison on every stronghold portal room.
 */
public final class GliderMobSpawner {
    private static final int CHECK_TICKS = 20 * 3;
    /** Raised with the wider spawn ring so sky density stays similar. */
    private static final double BASE_CHANCE = 0.42;
    private static final double CHANCE_PER_BLOCK = 0.4 / 1000;
    private static final double MAX_CHANCE = 0.85;
    /** Wider ring holds more groups before the cap. */
    private static final int MAX_NEARBY = 32;
    private static final double NEARBY_RANGE = 360;
    /**
     * Client tracking is 10 chunks (160 blocks). Spawns stay inside that so packs are visible. Follow range is 48, so
     * the usual ring is past aggro; a rare roll puts a group inside it.
     */
    private static final double VIEW_RANGE = 160;
    private static final double SAFE_MIN_DISTANCE = 72;
    private static final double SAFE_EXTRA_DISTANCE = 72;
    private static final double AGRO_MIN_DISTANCE = 28;
    private static final double AGRO_EXTRA_DISTANCE = 16;
    /** Truly rare — most packs should appear past follow range. */
    private static final float AGRO_SPAWN_CHANCE = 0.04F;
    /** Roughly even split with lone open-sky spawns. */
    private static final float STRUCTURE_GUARD_CHANCE = 0.5F;
    private static final int GUARD_PAIR_SIZE = 2;
    private static final int SOLO_SIZE = 1;
    private static final int MAX_GUARDS_PER_STRUCTURE = 4;
    /** Count existing guards around a structure / village intercept. */
    private static final double STRUCTURE_GUARD_COUNT_RANGE = 96;
    /** ±3 cells covers the 160-block view ring on the 80-block grid. */
    private static final int STRUCTURE_CELL_SEARCH = 3;
    private static final double GUARD_RADIUS_MIN = 10;
    private static final double GUARD_RADIUS_EXTRA = 18;
    /** Stay near the structure roof, not a mile above the column. */
    private static final int GUARD_HEIGHT_MIN = 4;
    private static final int GUARD_HEIGHT_EXTRA = 10;
    /** Tall pieces (mansions, ancient cities) need a deep probe for the real roof. */
    private static final int ROOF_PROBE_RISE = 96;
    /** Fallback above floorY when the column is unloaded or the center is an empty courtyard. */
    private static final int ROOF_FALLBACK_ABOVE_FLOOR = 28;
    private static final int ROOF_CLEARANCE = 6;
    /** Structures / packs stay inside entity view range. */
    private static final double GUARD_MAX_PLAYER_DISTANCE = 152;
    /** Beyond follow range so structure packs don't drop on top of you. */
    private static final double GUARD_MIN_PLAYER_DISTANCE = 56;
    /**
     * Past follow range (48) from the village footprint so zombies/skeletons do not peel off to murder villagers.
     * Live bounding boxes add half their horizontal size on top of this.
     */
    private static final double VILLAGE_CLEARANCE = 56;
    private static final double VILLAGE_CLEARANCE_EXTRA = 20;
    /** How close to the player a village intercept may sit (still past most aggro). */
    private static final double VILLAGE_MIN_PLAYER_GAP = 40;
    /** Unloaded villages: assume a mid footprint until the real box is known. */
    private static final double VILLAGE_DEFAULT_FOOTPRINT = 24;
    /**
     * Must stay above the farthest spawn. Vanilla's 128 and the old random idle despawn were wiping packs.
     */
    public static final int DESPAWN_DISTANCE = 256;
    /** Keep spawned packs inside view; margin covers far-side / member spread. */
    private static final double SPAWN_DESPAWN_MARGIN = DESPAWN_DISTANCE - VIEW_RANGE;
    /** Vertical offset from the player for open-sky packs only. */
    private static final int HEIGHT_BELOW = 24;
    private static final int HEIGHT_ABOVE = 28;
    private static final double MEMBER_SPREAD = 5;
    private static final int PLACE_ATTEMPTS = 16;

    private static final int FLEET_CHECK_TICKS = 20;
    private static final int FLEET_FIRST_DELAY_TICKS = 20 * 60 * 10;
    private static final int FLEET_GAP_TICKS = 20 * 60 * 5;
    /** Stay inside the normal 160-block client tracking ring so the whole fleet starts moving. */
    private static final double FLEET_SPAWN_MIN = 112;
    private static final double FLEET_SPAWN_EXTRA = 32;
    private static final int FLEET_HEIGHT_MIN = 24;
    private static final int FLEET_HEIGHT_EXTRA = 16;
    /** First wave in the repeating late-game cycle, used by /spawnfleet max. */
    private static final int MAX_WAVE = 16;

    private static final int PORTAL_GUARDS = 10;
    private static final double PORTAL_RING_RADIUS = 3;
    private static final int STRUCTURE_TYPE_ATTEMPTS = 6;
    private static final int PORTAL_CELL_SEARCH = 4;

    private GliderMobSpawner() {}

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.level();
        if (player.isSpectator() || level.getDifficulty() == Difficulty.PEACEFUL
            || !(level.getChunkSource().getGenerator() instanceof SkyChunkGenerator)) return;

        if (player.tickCount % CHECK_TICKS == 0) {
            tryGarrisonPortals(level, player);
            tryAmbientSpawn(level, player);
        }
        if (player.tickCount % FLEET_CHECK_TICKS == 0
            && ((SkyChunkGenerator) level.getChunkSource().getGenerator()).kind() != SkyKind.END) {
            tryFleetSpawn(player);
        }
    }

    /**
     * Force one ambient spawn using the same site rules as natural rolls (structure pair or open-sky solo).
     * Skips the chance roll and nearby cap. Challenge mode only rolls open-sky solos.
     */
    public static @Nullable SpawnReport forceSpawn(ServerPlayer player) {
        ServerLevel level = player.level();
        if (!(level.getChunkSource().getGenerator() instanceof SkyChunkGenerator)) return null;
        SpawnSite site = findAmbientSite(level, player, player.getRandom(), SkyRaidData.get(level).isChallenge());
        if (site == null) return null;
        int spawned = spawnAt(level, site, player, player.getRandom());
        return spawned <= 0 ? null : new SpawnReport(spawned, site.structure(), site.spawnCenter());
    }

    /** Force a fleet for the player's next wave number, or the late max wave when {@code max} is true. */
    public static @Nullable FleetReport forceFleet(ServerPlayer player, boolean max) {
        ServerLevel level = player.level();
        if (!(level.getChunkSource().getGenerator() instanceof SkyChunkGenerator generator)
            || generator.kind() == SkyKind.END) return null;
        SkyRaidData data = SkyRaidData.get(level);
        int wave = max ? MAX_WAVE : data.nextWaveNumber();
        WavePlan plan = wavePlan(wave);
        int bombers = plan.bomberLevels().length;
        int spawned = spawnFleet(level, player, player.getRandom(), plan);
        if (spawned <= 0) return null;
        announceFleet(player, wave, spawned, bombers);
        if (!max) {
            long next = level.getGameTime() + FLEET_GAP_TICKS;
            data.recordFleetSpawn(wave, next);
        }
        return new FleetReport(spawned, wave, bombers);
    }

    private static void tryAmbientSpawn(ServerLevel level, ServerPlayer player) {
        RandomSource random = player.getRandom();
        BlockPos spawn = level.getRespawnData().pos();
        double fromSpawn = Math.hypot(player.getX() - spawn.getX(), player.getZ() - spawn.getZ());
        double chance = Math.min(MAX_CHANCE, BASE_CHANCE + fromSpawn * CHANCE_PER_BLOCK);
        if (random.nextDouble() >= chance) return;
        if (countNearby(level, player) >= MAX_NEARBY) return;

        boolean challenge = SkyRaidData.get(level).isChallenge();
        SpawnSite site = findAmbientSite(level, player, random, challenge);
        if (site != null) spawnAt(level, site, player, random);
    }

    private static void tryFleetSpawn(ServerPlayer tickingPlayer) {
        ServerLevel level = tickingPlayer.level();
        SkyRaidData data = SkyRaidData.get(level);
        if (!data.isChallenge()) return;

        long now = level.getGameTime();
        if (!data.hasFleetSchedule()) {
            data.scheduleFirstFleet(now + FLEET_FIRST_DELAY_TICKS);
            return;
        }
        if (now < data.nextFleetTick()) return;

        List<ServerPlayer> eligible = new ArrayList<>();
        for (ServerPlayer candidate : level.getServer().getPlayerList().getPlayers()) {
            if (!candidate.isSpectator() && candidate.level().getDifficulty() != Difficulty.PEACEFUL
                && candidate.level().getChunkSource().getGenerator() instanceof SkyChunkGenerator generator
                && generator.kind() != SkyKind.END) {
                eligible.add(candidate);
            }
        }
        if (eligible.isEmpty()) return;
        ServerPlayer player = eligible.get(tickingPlayer.getRandom().nextInt(eligible.size()));
        ServerLevel targetLevel = player.level();
        int wave = data.nextWaveNumber();
        WavePlan plan = wavePlan(wave);
        int bombers = plan.bomberLevels().length;
        int spawned = spawnFleet(targetLevel, player, player.getRandom(), plan);
        if (spawned <= 0) return;
        announceFleet(player, wave, spawned, bombers);
        data.recordFleetSpawn(wave, now + FLEET_GAP_TICKS);
    }

    private static void announceFleet(ServerPlayer player, int wave, int spawned, int bombers) {
        player.sendSystemMessage(Component.literal("Wave " + wave + " incoming: " + spawned + " attackers"
            + (bombers > 0 ? " (" + bombers + " bomber" + (bombers == 1 ? "" : "s") + ")" : "") + "!"));
    }

    private static WavePlan wavePlan(int wave) {
        int phase = wave <= 15 ? wave : 16 + (wave - 16) % 5;
        return switch (phase) {
            case 1 -> new WavePlan(new int[] {1, 1}, new int[] {});
            case 2 -> new WavePlan(new int[] {1, 1, 1}, new int[] {});
            case 3 -> new WavePlan(new int[] {1, 1, 2}, new int[] {});
            case 4 -> new WavePlan(new int[] {1, 1, 2}, new int[] {1});
            case 5 -> new WavePlan(new int[] {2, 2, 2}, new int[] {});
            case 6 -> new WavePlan(new int[] {}, new int[] {1, 1, 1});
            case 7 -> new WavePlan(new int[] {2, 3, 3}, new int[] {1});
            case 8 -> new WavePlan(new int[] {2, 3, 3, 3}, new int[] {});
            case 9 -> new WavePlan(new int[] {3, 3, 3, 3}, new int[] {});
            case 10, 16 -> new WavePlan(new int[] {3, 3, 3, 3, 3}, new int[] {2});
            case 11, 14, 17, 19 -> new WavePlan(new int[] {3, 3, 3, 3, 3}, new int[] {});
            case 12 -> new WavePlan(new int[] {}, new int[] {1, 1, 1, 2, 2});
            case 13, 18 -> new WavePlan(new int[] {2, 3, 3, 3, 3}, new int[] {1});
            case 15, 20 -> new WavePlan(new int[] {2, 3, 3, 3, 3}, new int[] {});
            default -> throw new IllegalArgumentException("Invalid fleet wave " + wave);
        };
    }

    private static int[] ambientRaiderLevels(int latestWave) {
        for (int wave = latestWave; wave >= 1; wave--) {
            int[] levels = wavePlan(wave).raiderLevels();
            if (levels.length > 0) return levels;
        }
        throw new IllegalStateException("No regular raider wave available");
    }

    private record WavePlan(int[] raiderLevels, int[] bomberLevels) {}

    private static int spawnFleet(ServerLevel level, ServerPlayer player, RandomSource random, WavePlan plan) {
        Vec3 center = findFleetCenter(level, player, random);
        if (center == null) return 0;
        int[] raiders = plan.raiderLevels();
        int[] bombers = plan.bomberLevels();
        boolean firstZombie = random.nextBoolean();
        int spawned = 0;
        for (int i = 0; i < raiders.length; i++) {
            BlockPos pos = memberPos(center, random, true);
            boolean zombie = i == 0 ? firstZombie : i == 1 ? !firstZombie : random.nextBoolean();
            if (spawnOne(level, pos, center, Role.FLEET_RAIDER, zombie, random.nextFloat() * 360,
                player, raiders[i])) spawned++;
        }
        for (int bomberLevel : bombers) {
            BlockPos pos = memberPos(center, random, true);
            if (spawnOne(level, pos, center, Role.FLEET_BOMBER, false, random.nextFloat() * 360,
                player, bomberLevel)) spawned++;
        }
        return spawned;
    }

    private static BlockPos memberPos(Vec3 center, RandomSource random, boolean spread) {
        if (!spread) return BlockPos.containing(center);
        double angle = random.nextDouble() * Math.PI * 2;
        double dist = random.nextDouble() * MEMBER_SPREAD;
        return BlockPos.containing(
            center.x + Math.cos(angle) * dist,
            center.y + random.nextInt(3) - 1,
            center.z + Math.sin(angle) * dist);
    }

    private static @Nullable Vec3 findFleetCenter(ServerLevel level, ServerPlayer player, RandomSource random) {
        for (int attempt = 0; attempt < PLACE_ATTEMPTS; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = FLEET_SPAWN_MIN + random.nextDouble() * FLEET_SPAWN_EXTRA;
            double y = player.getY() + FLEET_HEIGHT_MIN + random.nextInt(FLEET_HEIGHT_EXTRA + 1);
            y = Mth.clamp(y, level.getMinY() + 8, level.getMaxY() - 2);
            Vec3 center = new Vec3(
                player.getX() + Math.cos(angle) * distance,
                y,
                player.getZ() + Math.sin(angle) * distance);
            if (isOpen(level, BlockPos.containing(center))) return center;
        }
        return null;
    }

    private static void tryGarrisonPortals(ServerLevel level, ServerPlayer player) {
        if (!(level.getChunkSource().getGenerator() instanceof SkyChunkGenerator generator)) return;
        if (generator.kind() != SkyKind.OVERWORLD) return;
        SkyRaidData data = SkyRaidData.get(level);
        long seed = level.getSeed();
        int playerCellX = Math.floorDiv(Mth.floor(player.getX()), SkyLayout.CELL_BLOCKS);
        int playerCellZ = Math.floorDiv(Mth.floor(player.getZ()), SkyLayout.CELL_BLOCKS);

        for (int dx = -PORTAL_CELL_SEARCH; dx <= PORTAL_CELL_SEARCH; dx++) {
            for (int dz = -PORTAL_CELL_SEARCH; dz <= PORTAL_CELL_SEARCH; dz++) {
                int cellX = playerCellX + dx;
                int cellZ = playerCellZ + dz;
                if (!couldBeStronghold(seed, cellX, cellZ)) continue;
                garrisonStronghold(level, data, cellX, cellZ, player.getRandom());
            }
        }
    }

    private static boolean couldBeStronghold(long seed, int cellX, int cellZ) {
        for (int attempt = 0; attempt < STRUCTURE_TYPE_ATTEMPTS; attempt++) {
            SkyLayout.Choice choice = SkyLayout.pick(seed, cellX, cellZ, SkyKind.OVERWORLD, attempt);
            if (choice != null && choice.structure() == net.minecraft.world.level.levelgen.structure.BuiltinStructures.STRONGHOLD) {
                return true;
            }
        }
        return false;
    }

    private static void garrisonStronghold(ServerLevel level, SkyRaidData data, int cellX, int cellZ, RandomSource random) {
        int chunkX = cellX * SkyLayout.CELL_CHUNKS;
        int chunkZ = cellZ * SkyLayout.CELL_CHUNKS;
        LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
        if (chunk == null) return;

        Structure structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
            .getOrThrow(net.minecraft.world.level.levelgen.structure.BuiltinStructures.STRONGHOLD).value();
        StructureStart start = level.structureManager().getStartForStructure(structure, chunk);
        if (start == null || !start.isValid()) return;

        for (StructurePiece piece : start.getPieces()) {
            if (!(piece instanceof StrongholdPieces.PortalRoom portal)) continue;
            BoundingBox box = portal.getBoundingBox();
            BlockPos roomCenter = box.getCenter();
            BlockPos center = portalFrameCenter(level, box);
            if (center == null) continue;

            Vec3 patrol = new Vec3(center.getX() + 0.5, center.getY() + 2, center.getZ() + 0.5);
            List<BlockPos> positions = new ArrayList<>();
            for (int i = 0; i < PORTAL_GUARDS; i++) {
                BlockPos pos = portalGuardPosition(level, box, center, i, positions);
                if (pos == null) break;
                positions.add(pos);
            }
            if (positions.size() != PORTAL_GUARDS) continue;

            if (data.isPortalGarrisoned(roomCenter)) {
                AABB search = new AABB(box.minX(), box.minY(), box.minZ(), box.maxX() + 1,
                    box.maxY() + 1, box.maxZ() + 1).inflate(96);
                List<Mob> oldGuards = level.getEntitiesOfClass(Mob.class, search,
                    mob -> mob instanceof SkyGliderMob glider && glider.isPortalGuard());
                for (int i = 0; i < oldGuards.size(); i++) {
                    Mob guard = oldGuards.get(i);
                    ((SkyGliderMob) guard).setPatrolCenter(patrol);
                    if (!box.isInside(guard.blockPosition()) || guard.position().distanceToSqr(patrol) > 36) {
                        BlockPos pos = positions.get(i % positions.size());
                        guard.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, guard.getYRot(), 0);
                        guard.setDeltaMovement(Vec3.ZERO);
                        ((SkyGliderMob) guard).setGliderFlying(true);
                    }
                }
                data.markPortalGarrisonCorrected(roomCenter);
                continue;
            }

            int spawned = 0;
            for (int i = 0; i < positions.size(); i++) {
                double angle = (Math.PI * 2 * i) / PORTAL_GUARDS;
                if (spawnOne(level, positions.get(i), patrol, Role.PORTAL_GUARD, random.nextBoolean(),
                    (float) (angle * Mth.RAD_TO_DEG), null, 2)) {
                    spawned++;
                }
            }
            if (spawned > 0) data.markPortalGarrisoned(roomCenter);
        }
    }

    private static @Nullable BlockPos portalFrameCenter(ServerLevel level, BoundingBox box) {
        for (int chunkX = box.minX() >> 4; chunkX <= (box.maxX() >> 4); chunkX++) {
            for (int chunkZ = box.minZ() >> 4; chunkZ <= (box.maxZ() >> 4); chunkZ++) {
                if (level.getChunkSource().getChunkNow(chunkX, chunkZ) == null) return null;
            }
        }
        int count = 0;
        int sumX = 0;
        int sumY = 0;
        int sumZ = 0;
        for (int x = box.minX(); x <= box.maxX(); x++) {
            for (int y = box.minY(); y <= box.maxY(); y++) {
                for (int z = box.minZ(); z <= box.maxZ(); z++) {
                    if (level.getBlockState(new BlockPos(x, y, z)).is(Blocks.END_PORTAL_FRAME)) {
                        count++;
                        sumX += x;
                        sumY += y;
                        sumZ += z;
                    }
                }
            }
        }
        return count >= 8 ? new BlockPos(Math.round((float) sumX / count), Math.round((float) sumY / count),
            Math.round((float) sumZ / count)) : null;
    }

    private static @Nullable BlockPos portalGuardPosition(ServerLevel level, BoundingBox box, BlockPos center,
        int index, List<BlockPos> taken) {
        double angle = Math.PI * 2 * index / PORTAL_GUARDS;
        for (double radius : new double[] {PORTAL_RING_RADIUS, 4, 2}) {
            for (double offset : new double[] {0, 0.3, -0.3}) {
                int x = Mth.floor(center.getX() + Math.cos(angle + offset) * radius + 0.5);
                int z = Mth.floor(center.getZ() + Math.sin(angle + offset) * radius + 0.5);
                for (int height = 2; height <= 4; height++) {
                    BlockPos pos = new BlockPos(x, center.getY() + height, z);
                    if (box.isInside(pos) && isOpen(level, pos) && !taken.contains(pos)) return pos;
                }
            }
        }
        return null;
    }

    private static int spawnAt(ServerLevel level, SpawnSite site, ServerPlayer player, RandomSource random) {
        BlockPos centerPos = BlockPos.containing(site.spawnCenter());
        int[] availableTiers = ambientRaiderLevels(SkyRaidData.get(level).currentWaveNumber());
        int spawned = 0;
        for (int i = 0; i < site.groupSize(); i++) {
            double memberAngle = random.nextDouble() * Math.PI * 2;
            double memberDist = site.groupSize() == 1 ? 0 : random.nextDouble() * MEMBER_SPREAD;
            BlockPos pos = BlockPos.containing(
                site.spawnCenter().x + Math.cos(memberAngle) * memberDist,
                site.spawnCenter().y + (site.groupSize() == 1 ? 0 : random.nextInt(3) - 1),
                site.spawnCenter().z + Math.sin(memberAngle) * memberDist);
            if (!isOpen(level, pos)) pos = centerPos;
            int tier = site.structure() ? 2 : availableTiers[random.nextInt(availableTiers.length)];
            if (spawnOne(level, pos, site.patrolCenter(), Role.AMBIENT, random.nextBoolean(),
                random.nextFloat() * 360, null, tier)) {
                spawned++;
            }
        }
        return spawned;
    }

    public record SpawnReport(int count, boolean structure, Vec3 at) {}

    public record FleetReport(int count, int wave, int bombers) {}

    /**
     * Distance-only despawn for sky raiders. Vanilla also randomly deletes idle mobs past 32 blocks after 30s — that
     * cleared every structure guard sitting 100–200 out. Vertical separation is ignored so height bands do not count
     * against the ring. Portal guards persist with the chunk.
     */
    public static void checkDespawn(Mob mob) {
        if (mob instanceof SkyGliderMob glider && glider.isPortalGuard()) return;
        if (EventHooks.checkMobDespawn(mob)) return;
        if (mob.level().getDifficulty() == Difficulty.PEACEFUL && !mob.getType().isAllowedInPeaceful()) {
            mob.discard();
            return;
        }
        if (mob.isPersistenceRequired() || mob.requiresCustomPersistence()) return;
        Entity player = mob.level().getNearestPlayer(mob, -1.0);
        if (player == null) return;

        double horizSqr = horizontalDistanceSqr(player, mob.position());
        double despawnSqr = (double) DESPAWN_DISTANCE * DESPAWN_DISTANCE;
        if (horizSqr > despawnSqr && mob.removeWhenFarAway(horizSqr)) {
            mob.discard();
        }
    }

    private static double horizontalDistanceSqr(Entity from, Vec3 to) {
        double dx = from.getX() - to.x;
        double dz = from.getZ() - to.z;
        return dx * dx + dz * dz;
    }

    private static boolean withinSpawnRing(ServerPlayer player, Vec3 pos) {
        double max = DESPAWN_DISTANCE - SPAWN_DESPAWN_MARGIN;
        return horizontalDistanceSqr(player, pos) <= max * max;
    }

    private static @Nullable SpawnSite findAmbientSite(ServerLevel level, ServerPlayer player, RandomSource random,
        boolean challenge) {
        if (challenge) return findOpenSkySolo(level, player, random);

        boolean preferStructure = random.nextFloat() < STRUCTURE_GUARD_CHANCE;
        if (preferStructure) {
            SpawnSite guard = findStructureGuard(level, player, random);
            if (guard != null) return guard;
            return findOpenSkySolo(level, player, random);
        }
        SpawnSite solo = findOpenSkySolo(level, player, random);
        if (solo != null) return solo;
        return findStructureGuard(level, player, random);
    }

    private static @Nullable SpawnSite findOpenSkySolo(ServerLevel level, ServerPlayer player, RandomSource random) {
        Vec3 open = findOpenSky(level, player, random);
        return open == null ? null : new SpawnSite(open, open, false, SOLO_SIZE);
    }

    /**
     * Hang a pair around a nearby sky-structure column so they read as guards. Skips structures that already have
     * {@link #MAX_GUARDS_PER_STRUCTURE} raiders nearby. Villages spawn on the line between you and the village.
     */
    private static @Nullable SpawnSite findStructureGuard(ServerLevel level, ServerPlayer player, RandomSource random) {
        if (!(level.getChunkSource().getGenerator() instanceof SkyChunkGenerator generator)) return null;
        SkyKind kind = generator.kind();
        long seed = level.getSeed();
        int playerCellX = Math.floorDiv(Mth.floor(player.getX()), SkyLayout.CELL_BLOCKS);
        int playerCellZ = Math.floorDiv(Mth.floor(player.getZ()), SkyLayout.CELL_BLOCKS);

        List<StructureTarget> targets = new ArrayList<>();
        for (int dx = -STRUCTURE_CELL_SEARCH; dx <= STRUCTURE_CELL_SEARCH; dx++) {
            for (int dz = -STRUCTURE_CELL_SEARCH; dz <= STRUCTURE_CELL_SEARCH; dz++) {
                int cellX = playerCellX + dx;
                int cellZ = playerCellZ + dz;
                SkyLayout.Choice choice = SkyLayout.pick(seed, cellX, cellZ, kind, 0);
                if (choice == null) continue;
                StructureTarget target = structureTarget(level, cellX, cellZ, choice);
                if (target == null) continue;
                double toPlayer = Math.hypot(target.pos().x - player.getX(), target.pos().z - player.getZ());
                if (toPlayer > GUARD_MAX_PLAYER_DISTANCE || toPlayer < GUARD_MIN_PLAYER_DISTANCE) continue;
                // Village intercept needs room for keepout toward the player inside the view ring.
                if (target.village() && toPlayer < target.keepout() + VILLAGE_MIN_PLAYER_GAP) continue;
                // Need room for a full pair without going over the per-structure cap.
                if (countGuardsNear(level, target.pos()) > MAX_GUARDS_PER_STRUCTURE - GUARD_PAIR_SIZE) continue;
                targets.add(target);
            }
        }
        if (targets.isEmpty()) return null;

        StructureTarget target = targets.get(random.nextInt(targets.size()));
        if (target.village()) return placeVillageIntercept(level, player, random, target);
        return placeFarSideGuard(level, player, random, target.pos());
    }

    /** Ordinary structures: orbit the far side of the roof. */
    private static @Nullable SpawnSite placeFarSideGuard(ServerLevel level, ServerPlayer player, RandomSource random, Vec3 anchor) {
        Vec3 awayFromPlayer = new Vec3(anchor.x - player.getX(), 0, anchor.z - player.getZ());
        if (awayFromPlayer.lengthSqr() < 1.0E-4) {
            awayFromPlayer = new Vec3(1, 0, 0);
        } else {
            awayFromPlayer = awayFromPlayer.normalize();
        }

        for (int attempt = 0; attempt < PLACE_ATTEMPTS; attempt++) {
            double angle = Math.atan2(awayFromPlayer.z, awayFromPlayer.x)
                + (random.nextDouble() - 0.5) * Math.PI;
            double radius = GUARD_RADIUS_MIN + random.nextDouble() * GUARD_RADIUS_EXTRA;
            double y = anchor.y + GUARD_HEIGHT_MIN + random.nextInt(GUARD_HEIGHT_EXTRA);
            y = Mth.clamp(y, level.getMinY() + 8, level.getMaxY() - 2);
            Vec3 center = new Vec3(
                anchor.x + Math.cos(angle) * radius,
                y,
                anchor.z + Math.sin(angle) * radius);
            if (!isOpen(level, BlockPos.containing(center))) continue;
            if (Math.hypot(center.x - player.getX(), center.z - player.getZ()) < GUARD_MIN_PLAYER_DISTANCE) continue;
            if (!withinSpawnRing(player, center)) continue;
            return new SpawnSite(center, anchor, true, GUARD_PAIR_SIZE);
        }
        Vec3 fallback = new Vec3(anchor.x, anchor.y + GUARD_HEIGHT_MIN, anchor.z);
        if (isOpen(level, BlockPos.containing(fallback)) && withinSpawnRing(player, fallback)
            && Math.hypot(fallback.x - player.getX(), fallback.z - player.getZ()) >= GUARD_MIN_PLAYER_DISTANCE) {
            return new SpawnSite(fallback, anchor, true, GUARD_PAIR_SIZE);
        }
        return null;
    }

    /**
     * Villages: sit between the player and the village, outside {@code keepout}, and patrol that intercept so they do
     * not orbit into villager aggro range.
     */
    private static @Nullable SpawnSite placeVillageIntercept(ServerLevel level, ServerPlayer player, RandomSource random,
        StructureTarget village) {
        Vec3 towardPlayer = new Vec3(player.getX() - village.pos().x, 0, player.getZ() - village.pos().z);
        if (towardPlayer.lengthSqr() < 1.0E-4) return null;
        towardPlayer = towardPlayer.normalize();

        for (int attempt = 0; attempt < PLACE_ATTEMPTS; attempt++) {
            double fromVillage = village.keepout() + random.nextDouble() * VILLAGE_CLEARANCE_EXTRA;
            double side = (random.nextDouble() - 0.5) * 16;
            Vec3 tangent = new Vec3(-towardPlayer.z, 0, towardPlayer.x);
            double y = village.pos().y + GUARD_HEIGHT_MIN + random.nextInt(GUARD_HEIGHT_EXTRA);
            y = Mth.clamp(y, level.getMinY() + 8, level.getMaxY() - 2);
            Vec3 center = village.pos().add(towardPlayer.scale(fromVillage)).add(tangent.scale(side));
            center = new Vec3(center.x, y, center.z);
            double toPlayer = Math.hypot(center.x - player.getX(), center.z - player.getZ());
            double toVillage = Math.hypot(center.x - village.pos().x, center.z - village.pos().z);
            if (toPlayer < VILLAGE_MIN_PLAYER_GAP || toPlayer > VIEW_RANGE) continue;
            if (toVillage < village.keepout()) continue;
            if (!withinSpawnRing(player, center)) continue;
            if (!isOpen(level, BlockPos.containing(center))) continue;
            // Patrol the intercept, not the village — otherwise idle paths walk them into the doors.
            return new SpawnSite(center, center, true, GUARD_PAIR_SIZE);
        }
        return null;
    }

    /**
     * Prefer the live structure bounding box when that chunk is loaded. Otherwise fall back to the generation-chunk
     * anchor plus a roof probe. Returns null when the chunk is loaded but has no valid start.
     */
    private static @Nullable StructureTarget structureTarget(ServerLevel level, int cellX, int cellZ, SkyLayout.Choice choice) {
        boolean village = SkyLayout.isVillage(choice.structure());
        int chunkX = cellX * SkyLayout.CELL_CHUNKS;
        int chunkZ = cellZ * SkyLayout.CELL_CHUNKS;
        LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
        if (chunk != null) {
            Structure structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(choice.structure()).value();
            StructureStart start = level.structureManager().getStartForStructure(structure, chunk);
            if (start == null || !start.isValid()) return null;
            BoundingBox box = start.getBoundingBox();
            BlockPos center = box.getCenter();
            double roofY = Mth.clamp(box.maxY() + ROOF_CLEARANCE, level.getMinY() + 8, level.getMaxY() - 4);
            Vec3 pos = new Vec3(center.getX() + 0.5, roofY, center.getZ() + 0.5);
            // Half the wider horizontal span + follow-range buffer past the outer buildings.
            double footprint = 0.5 * Math.max(box.maxX() - box.minX(), box.maxZ() - box.minZ());
            double keepout = village ? footprint + VILLAGE_CLEARANCE : 0;
            return new StructureTarget(pos, village, keepout);
        }

        double structureX = SkyLayout.structureAnchorX(cellX);
        double structureZ = SkyLayout.structureAnchorZ(cellZ);
        double roofY = structureRoofY(level, structureX, structureZ, choice.floorY());
        Vec3 pos = new Vec3(structureX + 0.5, roofY, structureZ + 0.5);
        double keepout = village ? VILLAGE_DEFAULT_FOOTPRINT + VILLAGE_CLEARANCE : 0;
        return new StructureTarget(pos, village, keepout);
    }

    private record StructureTarget(Vec3 pos, boolean village, double keepout) {}

    /**
     * Highest solid near the generation-chunk anchor, plus clearance. Probes around that point because pieces sprawl
     * from the SW chunk, not the cell midpoint.
     */
    private static double structureRoofY(ServerLevel level, double structureX, double structureZ, int floorY) {
        int cx = Mth.floor(structureX);
        int cz = Mth.floor(structureZ);
        int highest = -1;
        int[][] offsets = {
            {0, 0}, {8, 0}, {-8, 0}, {0, 8}, {0, -8},
            {12, 12}, {12, -12}, {-12, 12}, {-12, -12},
            {16, 0}, {-16, 0}, {0, 16}, {0, -16},
            {24, 8}, {8, 24}, {-8, 24}, {24, -8}
        };
        for (int[] offset : offsets) {
            highest = Math.max(highest, highestSolidY(level, cx + offset[0], cz + offset[1], floorY, ROOF_PROBE_RISE));
        }
        if (highest >= floorY) {
            return Mth.clamp(highest + ROOF_CLEARANCE, level.getMinY() + 8, level.getMaxY() - 4);
        }
        return Mth.clamp(floorY + ROOF_FALLBACK_ABOVE_FLOOR, level.getMinY() + 8, level.getMaxY() - 4);
    }

    private static int highestSolidY(ServerLevel level, int x, int z, int floorY, int maxRise) {
        int top = Math.min(level.getMaxY() - 2, floorY + maxRise);
        int highest = -1;
        for (int y = floorY; y <= top; y++) {
            if (!level.getBlockState(new BlockPos(x, y, z)).isAir()) highest = y;
        }
        return highest;
    }

    private static int countGuardsNear(ServerLevel level, Vec3 structurePos) {
        AABB box = new AABB(structurePos, structurePos).inflate(STRUCTURE_GUARD_COUNT_RANGE);
        return level.getEntitiesOfClass(Mob.class, box, mob -> mob instanceof SkyGliderMob glider
            && !glider.isFleetMember() && !glider.isPortalGuard()).size();
    }

    /**
     * Lone open-sky raiders: past follow range (or rarely close), and never in a cell that already has a structure.
     */
    private static @Nullable Vec3 findOpenSky(ServerLevel level, ServerPlayer player, RandomSource random) {
        if (!(level.getChunkSource().getGenerator() instanceof SkyChunkGenerator generator)) return null;
        SkyKind kind = generator.kind();
        long seed = level.getSeed();
        boolean agro = random.nextFloat() < AGRO_SPAWN_CHANCE;
        double minDistance = agro ? AGRO_MIN_DISTANCE : SAFE_MIN_DISTANCE;
        double extraDistance = agro ? AGRO_EXTRA_DISTANCE : SAFE_EXTRA_DISTANCE;
        for (int attempt = 0; attempt < PLACE_ATTEMPTS; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = minDistance + random.nextDouble() * extraDistance;
            double y = player.getY() - HEIGHT_BELOW + random.nextInt(HEIGHT_BELOW + HEIGHT_ABOVE + 1);
            y = Mth.clamp(y, level.getMinY() + 8, level.getMaxY() - 2);
            Vec3 center = new Vec3(
                player.getX() + Math.cos(angle) * distance,
                y,
                player.getZ() + Math.sin(angle) * distance);
            if (hasStructureColumn(seed, center, kind)) continue;
            if (!withinSpawnRing(player, center)) continue;
            if (isOpen(level, BlockPos.containing(center))) return center;
        }
        return null;
    }

    /** Structure columns belong to structures / their guards — open-sky packs stay out. */
    private static boolean hasStructureColumn(long seed, Vec3 pos, SkyKind kind) {
        int cellX = Math.floorDiv(Mth.floor(pos.x), SkyLayout.CELL_BLOCKS);
        int cellZ = Math.floorDiv(Mth.floor(pos.z), SkyLayout.CELL_BLOCKS);
        return SkyLayout.pick(seed, cellX, cellZ, kind, 0) != null;
    }

    private static boolean isOpen(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir();
    }

    private static int countNearby(ServerLevel level, ServerPlayer player) {
        return level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(NEARBY_RANGE),
            mob -> mob instanceof SkyGliderMob).size();
    }

    private enum Role {
        AMBIENT,
        FLEET_RAIDER,
        FLEET_BOMBER,
        PORTAL_GUARD
    }

    private static boolean spawnOne(ServerLevel level, BlockPos pos, Vec3 patrolCenter, Role role, boolean zombie, float yaw,
        @Nullable ServerPlayer fleetTarget, int raidLevel) {
        Mob mob = switch (role) {
            case FLEET_BOMBER -> ModEntities.GLIDER_CREEPER.get().create(level, EntitySpawnReason.EVENT);
            case AMBIENT, FLEET_RAIDER, PORTAL_GUARD -> zombie
                ? ModEntities.GLIDER_ZOMBIE.get().create(level, EntitySpawnReason.EVENT)
                : ModEntities.GLIDER_SKELETON.get().create(level, EntitySpawnReason.EVENT);
        };
        if (mob == null) return false;
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.EVENT, null);
        if (mob instanceof SkyGliderMob glider) {
            glider.setRaidLevel(raidLevel);
            glider.setPatrolCenter(patrolCenter);
            switch (role) {
                case FLEET_RAIDER, FLEET_BOMBER -> {
                    glider.setFleetMember(true);
                    if (fleetTarget != null) glider.setFleetTarget(fleetTarget);
                    glider.beginInbound();
                    glider.setGliderFlying(true);
                }
                case PORTAL_GUARD -> {
                    glider.setPortalGuard(true);
                    glider.setGliderFlying(true);
                }
                case AMBIENT -> {}
            }
        }
        level.addFreshEntity(mob);
        return true;
    }

    private record SpawnSite(Vec3 spawnCenter, Vec3 patrolCenter, boolean structure, int groupSize) {}
}
