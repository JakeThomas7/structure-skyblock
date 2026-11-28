package com.jacobthomas.structureskyblock.world;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.feature.EndSpikeFeature;

/**
 * Vanilla end spikes fill from the world floor up, which in a void becomes a solid column into the abyss. These towers
 * use the same ring and heights, but only the top {@link #PILLAR} blocks, so they hang among the end cities with a
 * crystal on each tip.
 */
public final class DragonTowers {
    /** How tall the floating obsidian pillar is under the crystal. */
    private static final int PILLAR = 48;

    private DragonTowers() {}

    static void place(WorldGenLevel level, ChunkAccess chunk) {
        BlockPos chunkOrigin = chunk.getPos().getWorldPosition();
        RandomSource random = RandomSource.create(level.getSeed());
        for (EndSpikeFeature.EndSpike spike : EndSpikeFeature.getSpikesForLevel(level)) {
            if (!spike.isCenterWithinChunk(chunkOrigin)) continue;
            placeTower(level, random, spike);
        }
    }

    private static void placeTower(WorldGenLevel level, RandomSource random, EndSpikeFeature.EndSpike spike) {
        int radius = spike.getRadius();
        int height = spike.getHeight();
        int base = height - PILLAR;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = spike.getCenterX() - radius; x <= spike.getCenterX() + radius; x++) {
            for (int z = spike.getCenterZ() - radius; z <= spike.getCenterZ() + radius; z++) {
                for (int y = base; y < height; y++) {
                    if (pos.set(x, y, z).distToLowCornerSqr(spike.getCenterX(), y, spike.getCenterZ()) <= radius * radius + 1) {
                        level.setBlock(pos, Blocks.OBSIDIAN.defaultBlockState(), 2);
                    }
                }
            }
        }

        if (spike.isGuarded()) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    for (int dy = 0; dy <= 3; dy++) {
                        boolean isXSide = Mth.abs(dx) == 2;
                        boolean isZSide = Mth.abs(dz) == 2;
                        boolean top = dy == 3;
                        if (!(isXSide || isZSide || top)) continue;
                        boolean xEdge = dx == -2 || dx == 2 || top;
                        boolean zEdge = dz == -2 || dz == 2 || top;
                        BlockState bars = Blocks.IRON_BARS.defaultBlockState()
                            .setValue(IronBarsBlock.NORTH, xEdge && dz != -2)
                            .setValue(IronBarsBlock.SOUTH, xEdge && dz != 2)
                            .setValue(IronBarsBlock.WEST, zEdge && dx != -2)
                            .setValue(IronBarsBlock.EAST, zEdge && dx != 2);
                        level.setBlock(pos.set(spike.getCenterX() + dx, height + dy, spike.getCenterZ() + dz), bars, 2);
                    }
                }
            }
        }

        EndCrystal crystal = EntityTypes.END_CRYSTAL.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (crystal == null) return;
        crystal.snapTo(spike.getCenterX() + 0.5, height + 1, spike.getCenterZ() + 0.5, random.nextFloat() * 360.0F, 0.0F);
        level.addFreshEntity(crystal);
        BlockPos crystalPos = crystal.blockPosition();
        level.setBlock(crystalPos.below(), Blocks.BEDROCK.defaultBlockState(), 2);
        level.setBlock(crystalPos, FireBlock.getState(level, crystalPos), 2);
    }
}
