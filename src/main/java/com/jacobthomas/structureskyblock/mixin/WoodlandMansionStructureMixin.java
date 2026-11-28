package com.jacobthomas.structureskyblock.mixin;

import com.jacobthomas.structureskyblock.world.SkyChunkGenerator;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.WoodlandMansionStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mansions fill cobblestone down to solid ground, which in the sky is a pillar to the bottom of the world. */
@Mixin(WoodlandMansionStructure.class)
public abstract class WoodlandMansionStructureMixin {
    @Inject(method = "afterPlace", at = @At("HEAD"), cancellable = true)
    private void structureskyblock$noFoundation(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator,
        RandomSource random, BoundingBox chunkBB, ChunkPos chunkPos, PiecesContainer pieces, CallbackInfo callback) {
        if (generator instanceof SkyChunkGenerator) callback.cancel();
    }
}
