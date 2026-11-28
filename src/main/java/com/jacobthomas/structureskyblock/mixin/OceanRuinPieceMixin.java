package com.jacobthomas.structureskyblock.mixin;

import com.jacobthomas.structureskyblock.world.SkyChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.structures.OceanRuinPieces;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Ocean ruins settle onto the sea floor when placed; in the sky they keep their lifted position. */
@Mixin(OceanRuinPieces.OceanRuinPiece.class)
public abstract class OceanRuinPieceMixin {
    @Shadow
    private int getHeight(BlockPos pos, BlockGetter level, BlockPos corner) {
        throw new AssertionError();
    }

    @Redirect(method = "postProcess",
        at = @At(value = "INVOKE", target = "getHeight(Lnet/minecraft/world/level/levelgen/Heightmap$Types;II)I"))
    private int structureskyblock$liftedFloor(WorldGenLevel level, Heightmap.Types type, int x, int z) {
        if (!SkyChunkGenerator.isSky(level)) return level.getHeight(type, x, z);
        return ((TemplateStructurePiece) (Object) this).templatePosition().getY();
    }

    @Redirect(method = "postProcess", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/levelgen/structure/structures/OceanRuinPieces$OceanRuinPiece;getHeight(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)I"))
    private int structureskyblock$skipSettling(OceanRuinPieces.OceanRuinPiece self, BlockPos pos, BlockGetter level, BlockPos corner) {
        if (level instanceof LevelReader reader && SkyChunkGenerator.isSky(reader)) return pos.getY();
        return this.getHeight(pos, level, corner);
    }
}
