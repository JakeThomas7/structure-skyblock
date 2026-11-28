package com.jacobthomas.structureskyblock.world;

import java.util.List;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * One structure per 80-block column. Neighboring columns use different height bands, 56 or 112 blocks
 * apart, so the islands stay separated vertically without leaving a gulf a short glide cannot cross.
 */
public final class SkyLayout {
    public static final int CELL_CHUNKS = 5;
    public static final int CELL_BLOCKS = CELL_CHUNKS * 16;
    /**
     * Structures generate from the SW corner chunk of each cell ({@code cell * CELL_CHUNKS}), not the cell center.
     * Block offset of that chunk's middle — matches {@link SkyStructurePlacer} / locate.
     */
    public static final int STRUCTURE_CHUNK_OFFSET = 8;
    private static final int BANDS = 3;
    private static final int BAND_GAP = 56;
    public static final int BIG_SPACING = 4;
    public static final int BIG_CLEARANCE = 2;
    private static final int BIG_CHANCE = 35;

    private SkyLayout() {}

    public record Choice(ResourceKey<Structure> structure, int floorY, boolean keepShip) {}

    public static Choice pick(long seed, int cellX, int cellZ, SkyKind kind, int attempt) {
        if (kind == SkyKind.OVERWORLD && cellX == 0 && cellZ == 0) return null;
        // The arrival obsidian platform sits just above this city, so the first End landing is a glide down.
        if (kind == SkyKind.END && cellX == 0 && cellZ == 0) {
            return new Choice(BuiltinStructures.END_CITY, floorY(kind, cellX, cellZ), false);
        }
        if (kind == SkyKind.OVERWORLD) {
            if (isBigCell(seed, cellX, cellZ)) {
                return new Choice(choose(BIG, seed, cellX, cellZ, 61 + attempt), floorY(kind, cellX, cellZ), false);
            }
            if (nearBigCell(seed, cellX, cellZ)) return null;
        }
        if (attempt == 0 && Long.remainderUnsigned(mix(seed, cellX, cellZ, 1), 100) < emptyChance(kind)) return null;

        ResourceKey<Structure> structure = choose(pool(kind, cellX, cellZ), seed, cellX, cellZ, 3 + attempt);
        boolean keepShip = structure == BuiltinStructures.END_CITY
            && Long.remainderUnsigned(mix(seed, cellX, cellZ, 50), 40) == 0;
        return new Choice(structure, floorY(kind, cellX, cellZ), keepShip);
    }

    /** Block X of the structure's generation chunk (cell SW corner + {@link #STRUCTURE_CHUNK_OFFSET}). */
    public static int structureAnchorX(int cellX) {
        return cellX * CELL_BLOCKS + STRUCTURE_CHUNK_OFFSET;
    }

    /** Block Z of the structure's generation chunk (cell SW corner + {@link #STRUCTURE_CHUNK_OFFSET}). */
    public static int structureAnchorZ(int cellZ) {
        return cellZ * CELL_BLOCKS + STRUCTURE_CHUNK_OFFSET;
    }

    public static boolean isVillage(ResourceKey<Structure> structure) {
        return structure == BuiltinStructures.VILLAGE_PLAINS
            || structure == BuiltinStructures.VILLAGE_DESERT
            || structure == BuiltinStructures.VILLAGE_SAVANNA
            || structure == BuiltinStructures.VILLAGE_TAIGA
            || structure == BuiltinStructures.VILLAGE_SNOWY;
    }

    /** Orthogonal neighbors never share a band, so the vertical gap is one or two steps. */
    public static int floorY(SkyKind kind, int cellX, int cellZ) {
        int lowest = switch (kind) {
            case OVERWORLD -> 72;
            case NETHER -> 40;
            case END -> 32;
        };
        return lowest + Math.floorMod(cellX + cellZ, BANDS) * BAND_GAP;
    }

    /**
     * Trial chambers and ancient cities reach about 120 blocks from their start, so they only sit on a sparse grid,
     * and every column within two cells of one is left empty.
     */
    public static boolean isBigCell(long seed, int cellX, int cellZ) {
        return Math.floorMod(cellX, BIG_SPACING) == 0 && Math.floorMod(cellZ, BIG_SPACING) == 0
            && Math.max(Math.abs(cellX), Math.abs(cellZ)) >= BIG_SPACING
            && Long.remainderUnsigned(mix(seed, cellX, cellZ, 60), 100) < BIG_CHANCE;
    }

    private static boolean nearBigCell(long seed, int cellX, int cellZ) {
        for (int dx = -BIG_CLEARANCE; dx <= BIG_CLEARANCE; dx++) {
            for (int dz = -BIG_CLEARANCE; dz <= BIG_CLEARANCE; dz++) {
                if ((dx != 0 || dz != 0) && isBigCell(seed, cellX + dx, cellZ + dz)) return true;
            }
        }
        return false;
    }

    private static ResourceKey<Structure> choose(List<Weighted> pool, long seed, int cellX, int cellZ, int salt) {
        int total = 0;
        for (Weighted entry : pool) total += entry.weight;
        int index = (int) Long.remainderUnsigned(mix(seed, cellX, cellZ, salt), total);
        for (Weighted entry : pool) {
            index -= entry.weight;
            if (index < 0) return entry.structure;
        }
        return pool.get(pool.size() - 1).structure;
    }

    private static int emptyChance(SkyKind kind) {
        return switch (kind) {
            case OVERWORLD -> 18;
            case NETHER -> 15;
            case END -> 28;
        };
    }

    private static List<Weighted> pool(SkyKind kind, int cellX, int cellZ) {
        return switch (kind) {
            case NETHER -> NETHER;
            case END -> END;
            case OVERWORLD -> Math.max(Math.abs(cellX), Math.abs(cellZ)) <= 2 ? OVERWORLD_NEAR_SPAWN : OVERWORLD;
        };
    }

    private static long mix(long seed, int x, int z, int salt) {
        long h = seed ^ (x * 341873128712L) ^ (z * 132897987541L) ^ (salt * 42317861L);
        h = (h ^ (h >>> 33)) * 0xff51afd7ed558ccdL;
        h = (h ^ (h >>> 33)) * 0xc4ceb9fe1a85ec53L;
        return h ^ (h >>> 33);
    }

    private record Weighted(ResourceKey<Structure> structure, int weight) {}

    private static final List<Weighted> OVERWORLD = List.of(
        new Weighted(BuiltinStructures.RUINED_PORTAL_STANDARD, 6),
        new Weighted(BuiltinStructures.RUINED_PORTAL_DESERT, 3),
        new Weighted(BuiltinStructures.RUINED_PORTAL_JUNGLE, 3),
        new Weighted(BuiltinStructures.RUINED_PORTAL_MOUNTAIN, 3),
        new Weighted(BuiltinStructures.SHIPWRECK, 6),
        new Weighted(BuiltinStructures.SHIPWRECK_BEACHED, 4),
        new Weighted(BuiltinStructures.DESERT_PYRAMID, 5),
        new Weighted(BuiltinStructures.JUNGLE_TEMPLE, 5),
        new Weighted(BuiltinStructures.SWAMP_HUT, 5),
        new Weighted(BuiltinStructures.IGLOO, 4),
        new Weighted(BuiltinStructures.PILLAGER_OUTPOST, 5),
        new Weighted(BuiltinStructures.VILLAGE_PLAINS, 4),
        new Weighted(BuiltinStructures.VILLAGE_DESERT, 3),
        new Weighted(BuiltinStructures.VILLAGE_SAVANNA, 3),
        new Weighted(BuiltinStructures.VILLAGE_TAIGA, 3),
        new Weighted(BuiltinStructures.VILLAGE_SNOWY, 3),
        new Weighted(BuiltinStructures.TRAIL_RUINS, 4),
        new Weighted(BuiltinStructures.OCEAN_RUIN_COLD, 3),
        new Weighted(BuiltinStructures.OCEAN_RUIN_WARM, 3),
        new Weighted(BuiltinStructures.ABANDONED_CAMP_FOREST, 4),
        new Weighted(BuiltinStructures.ABANDONED_CAMP_MEADOW, 3),
        new Weighted(BuiltinStructures.ABANDONED_CAMP_TAIGA, 3),
        new Weighted(BuiltinStructures.ABANDONED_CAMP_SAVANNA, 3),
        new Weighted(BuiltinStructures.ABANDONED_CAMP_SNOWY_TAIGA, 2),
        new Weighted(BuiltinStructures.ABANDONED_CAMP_SWAMP, 2),
        new Weighted(BuiltinStructures.ABANDONED_CAMP_BAMBOO_JUNGLE, 2),
        new Weighted(BuiltinStructures.END_CITY, 3),
        new Weighted(BuiltinStructures.STRONGHOLD, 2)
    );

    /** End ships and sprawling strongholds stay off the starting platform. */
    private static final List<Weighted> OVERWORLD_NEAR_SPAWN = OVERWORLD.stream()
        .filter(entry -> entry.structure != BuiltinStructures.END_CITY && entry.structure != BuiltinStructures.STRONGHOLD)
        .toList();

    private static final List<Weighted> BIG = List.of(
        new Weighted(BuiltinStructures.TRIAL_CHAMBERS, 4),
        new Weighted(BuiltinStructures.ANCIENT_CITY, 3),
        new Weighted(BuiltinStructures.WOODLAND_MANSION, 3)
    );

    private static final List<Weighted> NETHER = List.of(
        new Weighted(BuiltinStructures.FORTRESS, 5),
        new Weighted(BuiltinStructures.BASTION_REMNANT, 4),
        new Weighted(BuiltinStructures.RUINED_PORTAL_NETHER, 6)
    );

    private static final List<Weighted> END = List.of(new Weighted(BuiltinStructures.END_CITY, 1));
}
