package com.jacobthomas.structureskyblock.mixin;

import net.minecraft.world.level.levelgen.structure.ScatteredFeaturePiece;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ScatteredFeaturePiece.class)
public interface ScatteredFeaturePieceAccessor {
    @Accessor("heightPosition")
    void structureskyblock$setHeightPosition(int heightPosition);
}
