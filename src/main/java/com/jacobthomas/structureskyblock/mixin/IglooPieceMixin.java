package com.jacobthomas.structureskyblock.mixin;

import com.jacobthomas.structureskyblock.world.SkyChunkGenerator;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.structures.IglooPieces;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Igloo pieces are built at Y=90 and shifted by {@code surface - 91}; in the sky they keep their lifted position. */
@Mixin(IglooPieces.IglooPiece.class)
public abstract class IglooPieceMixin {
    @Redirect(method = "postProcess",
        at = @At(value = "INVOKE", target = "getHeight(Lnet/minecraft/world/level/levelgen/Heightmap$Types;II)I"))
    private int structureskyblock$liftedSurface(WorldGenLevel level, Heightmap.Types type, int x, int z) {
        return SkyChunkGenerator.isSky(level) ? 91 : level.getHeight(type, x, z);
    }
}
