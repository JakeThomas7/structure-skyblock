package com.jacobthomas.structureskyblock.world;

import com.jacobthomas.structureskyblock.StructureSkyblock;
import com.jacobthomas.structureskyblock.mixin.ScatteredFeaturePieceAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.EndCityPieces;
import net.minecraft.world.level.levelgen.structure.structures.ShipwreckPieces;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.jspecify.annotations.Nullable;

/** Builds one vanilla structure per column and lifts it to that column's floor. */
final class SkyStructurePlacer {
    private static final Identifier SHIP = Identifier.withDefaultNamespace("end_city/ship");
    private static final int TYPE_ATTEMPTS = 6;
    private static final int SHIP_RETRIES = 24;

    private SkyStructurePlacer() {}

    static void place(ChunkGenerator generator, BiomeSource biomes, SkyKind kind, RegistryAccess registries,
        ChunkGeneratorStructureState state, StructureManager structures, ChunkAccess chunk,
        StructureTemplateManager templates, ResourceKey<Level> level) {
        int chunkX = chunk.getPos().x();
        int chunkZ = chunk.getPos().z();
        if (Math.floorMod(chunkX, SkyLayout.CELL_CHUNKS) != 0 || Math.floorMod(chunkZ, SkyLayout.CELL_CHUNKS) != 0) return;

        int cellX = Math.floorDiv(chunkX, SkyLayout.CELL_CHUNKS);
        int cellZ = Math.floorDiv(chunkZ, SkyLayout.CELL_CHUNKS);
        long seed = state.getLevelSeed();
        if (SkyLayout.pick(seed, cellX, cellZ, kind, 0) == null) return;

        Climate.Sampler climate = state.randomState().createClimateSampler(SamplerContext.EMPTY_UNCACHED);
        for (int attempt = 0; attempt < TYPE_ATTEMPTS; attempt++) {
            SkyLayout.Choice choice = SkyLayout.pick(seed, cellX, cellZ, kind, attempt);
            if (choice == null) continue;
            try {
                Holder<Structure> holder = registries.lookupOrThrow(Registries.STRUCTURE).getOrThrow(choice.structure());
                StructureStart start = generate(generator, biomes, holder, choice, registries, state, chunk, templates, level, climate, seed);
                if (start == null || !start.isValid()) continue;
                structures.setStartForStructure(start.getStructure(), start, chunk);
                return;
            } catch (RuntimeException exception) {
                StructureSkyblock.LOGGER.warn("Could not place {} at chunk {}, {}", choice.structure().identifier(), chunkX, chunkZ, exception);
            }
        }
    }

    private static @Nullable StructureStart generate(ChunkGenerator generator, BiomeSource biomes, Holder<Structure> holder,
        SkyLayout.Choice choice, RegistryAccess registries, ChunkGeneratorStructureState state, ChunkAccess chunk,
        StructureTemplateManager templates, ResourceKey<Level> level, Climate.Sampler climate, long seed) {
        int tries = choice.keepShip() ? SHIP_RETRIES : 4;
        StructureStart fallback = null;
        for (int tryIndex = 0; tryIndex < tries; tryIndex++) {
            StructureStart start = holder.value().generate(holder, level, registries, generator, biomes, climate, state.randomState(),
                templates, seed + tryIndex * 341873128712L + choice.structure().identifier().hashCode(), chunk.getPos(), 0, chunk, biome -> true);
            if (!start.isValid()) continue;
            boolean hasShip = containsShip(start, templates);
            if (choice.keepShip() && !hasShip) {
                fallback = start;
                continue;
            }
            fallback = start;
            break;
        }
        if (fallback == null) return null;
        return lift(fallback, choice, chunk, templates);
    }

    /** Ships are the only elytra source, so ordinary End cities lose that piece. */
    private static StructureStart lift(StructureStart start, SkyLayout.Choice choice, ChunkAccess chunk, StructureTemplateManager templates) {
        List<StructurePiece> pieces = new ArrayList<>(start.getPieces());
        if (!choice.keepShip()) pieces.removeIf(piece -> isShip(piece, templates));
        if (pieces.isEmpty()) return StructureStart.INVALID_START;

        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (StructurePiece piece : pieces) {
            BoundingBox box = piece.getBoundingBox();
            minY = Math.min(minY, box.minY());
            maxY = Math.max(maxY, box.maxY());
        }
        int dy = choice.floorY() - minY;
        if (maxY + dy >= chunk.getMaxY()) dy = chunk.getMaxY() - maxY - 1;
        if (minY + dy <= chunk.getMinY()) return StructureStart.INVALID_START;
        for (StructurePiece piece : pieces) {
            piece.move(0, dy, 0);
            pinHeight(piece);
        }
        return new StructureStart(start.getStructure(), chunk.getPos(), 0, new PiecesContainer(pieces));
    }

    /** Temples, huts and shipwrecks measure the ground when placed; a fixed height makes them skip that and stay lifted. */
    private static void pinHeight(StructurePiece piece) {
        if (piece instanceof ScatteredFeaturePiece) {
            ((ScatteredFeaturePieceAccessor) piece).structureskyblock$setHeightPosition(piece.getBoundingBox().minY());
        } else if (piece instanceof ShipwreckPieces.ShipwreckPiece shipwreck) {
            shipwreck.adjustPositionHeight(shipwreck.templatePosition().getY());
        }
    }

    private static boolean containsShip(StructureStart start, StructureTemplateManager templates) {
        for (StructurePiece piece : start.getPieces()) {
            if (isShip(piece, templates)) return true;
        }
        return false;
    }

    private static boolean isShip(StructurePiece piece, StructureTemplateManager templates) {
        if (!(piece instanceof EndCityPieces.EndCityPiece endPiece)) return false;
        StructureTemplate ship = templates.get(SHIP).orElse(null);
        return ship != null && endPiece.template() == ship;
    }
}
