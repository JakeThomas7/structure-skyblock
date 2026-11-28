package com.jacobthomas.structureskyblock.world;

import com.jacobthomas.structureskyblock.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.EndFeatures;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.ChunkAccess;
/** Starting islands in the Overworld, and an End return gate. */
public final class SpawnPad {
    public static final int OVERWORLD_Y = 224;
    public static final BlockPos OVERWORLD_SPAWN = StartingIsland.SPAWN;

    private SpawnPad() {}

    static void place(WorldGenLevel level, ChunkAccess chunk, SkyChunkGenerator generator) {
        if (generator.kind() == SkyKind.OVERWORLD) StartingIsland.place(level, chunk);
        if (generator.kind() == SkyKind.END) {
            DragonTowers.place(level, chunk);
            placeEndReturn(level, chunk, generator);
        }
    }

    /**
     * Supplies and a return gate beside the arrival platform. The dragon fight also places its own podium at the
     * origin when it starts; this one is an early way home.
     */
    private static void placeEndReturn(WorldGenLevel level, ChunkAccess chunk, SkyChunkGenerator generator) {
        BlockPos gate = new BlockPos(104, 49, 8);
        if (!chunk.getPos().equals(ChunkPos.containing(gate))) return;

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = 98; x <= 110; x++) {
            for (int z = 3; z <= 12; z++) {
                level.setBlock(pos.set(x, 48, z), Blocks.END_STONE.defaultBlockState(), 2);
            }
        }
        BlockPos chestPos = new BlockPos(100, 49, 6);
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 2);
        if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) fillChest(chest);

        level.registryAccess().lookupOrThrow(Registries.FEATURE).get(EndFeatures.END_PODIUM_ACTIVE).ifPresent(feature ->
            feature.value().place(level, generator, RandomSource.create(level.getSeed()), gate));
    }

    private static void fillChest(ChestBlockEntity chest) {
        // Damageable items stack to 1, so each glider needs its own slot.
        Item glider = ModItems.WOOL_GLIDER.get();
        chest.setItem(0, new ItemStack(glider));
        chest.setItem(1, new ItemStack(glider));
        chest.setItem(2, new ItemStack(ModItems.EMBER_PUFF.get(), 8));
        chest.setItem(3, new ItemStack(Items.WOOL.pick(DyeColor.WHITE), 16));
        chest.setItem(4, new ItemStack(Items.STICK, 16));
    }

}
