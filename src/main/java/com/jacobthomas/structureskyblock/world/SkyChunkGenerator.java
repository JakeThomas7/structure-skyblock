package com.jacobthomas.structureskyblock.world;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jspecify.annotations.Nullable;

/** Air, a start pad, and structures hung in the sky. Vanilla features are not run. */
public final class SkyChunkGenerator extends ChunkGenerator {
    public static final MapCodec<SkyChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        Biome.CODEC.fieldOf("biome").forGetter(SkyChunkGenerator::biome),
        SkyKind.CODEC.fieldOf("kind").forGetter(SkyChunkGenerator::kind)
    ).apply(instance, SkyChunkGenerator::new));

    private static final BiomeGenerationSettings NO_FEATURES = new BiomeGenerationSettings.PlainBuilder().build();
    /** Flat stand-in so structure height checks see ground instead of the void. Pieces are moved afterward. */
    private static final int STRUCTURE_GROUND = 80;

    private final Holder<Biome> biome;
    private final SkyKind kind;

    public SkyChunkGenerator(Holder<Biome> biome, SkyKind kind) {
        super(new FixedBiomeSource(biome), ignored -> NO_FEATURES);
        this.biome = biome;
        this.kind = kind;
    }

    public Holder<Biome> biome() { return biome; }

    public SkyKind kind() { return kind; }

    /** Vanilla pieces that snap to the terrain heightmap would fall to the bottom of a void, so they keep their lifted height here. */
    public static boolean isSky(LevelReader level) {
        return level instanceof WorldGenLevel worldGen && worldGen.getLevel().getChunkSource().getGenerator() instanceof SkyChunkGenerator;
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() { return CODEC; }

    @Override
    public BiomeGenerationSettings getBiomeGenerationSettings(Holder<Biome> ignored) { return NO_FEATURES; }

    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> sets, RandomState random, long seed) {
        return ChunkGeneratorStructureState.createForFlat(random, seed, ChunkPos.ZERO, biomeSource, Stream.empty());
    }

    @Override
    public void createStructures(net.minecraft.core.RegistryAccess registries, ChunkGeneratorStructureState state, StructureManager structures,
        ChunkAccess chunk, StructureTemplateManager templates, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> level) {
        SkyStructurePlacer.place(this, biomeSource, kind, registries, state, structures, chunk, templates, level);
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
        super.applyBiomeDecoration(level, chunk, structures);
        SpawnPad.place(level, chunk, this);
    }

    @Override
    public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState random, StructureManager structures,
        BiomeManager biomes, @Nullable WorldGenRegion carverRegion, Set<Holder<Biome>> possibleBiomes) {
        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {}

    @Override
    public int getSeaLevel() {
        return kind == SkyKind.NETHER ? 32 : 63;
    }

    @Override
    public int getMinY() {
        return kind == SkyKind.OVERWORLD ? -64 : 0;
    }

    @Override
    public int getGenDepth() {
        return kind == SkyKind.OVERWORLD ? 384 : 256;
    }

    @Override
    public int getSpawnHeight(LevelHeightAccessor height) {
        return kind == SkyKind.OVERWORLD ? SpawnPad.OVERWORLD_Y + 1 : 64;
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor height, RandomState random) {
        return Math.min(height.getMaxY() - 1, Math.max(height.getMinY() + 1, STRUCTURE_GROUND));
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor height, RandomState random) {
        BlockState[] states = new BlockState[height.getHeight()];
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int i = 0; i < states.length; i++) states[i] = air;
        return new NoiseColumn(height.getMinY(), states);
    }

    @Override
    public void addDebugScreenInfo(List<String> lines, RandomState random, BlockPos pos, SamplerContext context) {
        lines.add("Structure sky: " + kind.getSerializedName());
    }

    @Override
    public @Nullable Pair<BlockPos, Holder<Structure>> findNearestMapStructure(ServerLevel level, HolderSet<Structure> wanted,
        BlockPos from, int radius, boolean createReference) {
        var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        int cells = Math.max(1, (radius + SkyLayout.CELL_CHUNKS - 1) / SkyLayout.CELL_CHUNKS);
        int originX = Math.floorDiv(from.getX(), SkyLayout.CELL_BLOCKS);
        int originZ = Math.floorDiv(from.getZ(), SkyLayout.CELL_BLOCKS);
        Pair<BlockPos, Holder<Structure>> nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (int dx = -cells; dx <= cells; dx++) {
            for (int dz = -cells; dz <= cells; dz++) {
                SkyLayout.Choice choice = SkyLayout.pick(level.getSeed(), originX + dx, originZ + dz, kind, 0);
                if (choice == null) continue;
                Holder<Structure> holder = registry.getOrThrow(choice.structure());
                if (!wanted.contains(holder)) continue;
                BlockPos pos = new BlockPos(SkyLayout.structureAnchorX(originX + dx), choice.floorY(),
                    SkyLayout.structureAnchorZ(originZ + dz));
                double distance = pos.distSqr(from);
                if (distance < nearestDistance) {
                    nearestDistance = distance;
                    nearest = Pair.of(pos, holder);
                }
            }
        }
        return nearest;
    }
}
