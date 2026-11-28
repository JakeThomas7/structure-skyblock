package com.jacobthomas.structureskyblock.mixin;

import com.jacobthomas.structureskyblock.world.SkyChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Temple foundations, swamp hut stilts and fortress pillars fill down until they reach ground. In the sky there is
 * none, so they would run to the bottom of the world; here they stop after a short stub.
 */
@Mixin(StructurePiece.class)
public abstract class StructurePieceMixin {
    @Unique
    private static final int structureskyblock$SKY_COLUMN_DEPTH = 4;

    @Shadow
    protected abstract BlockPos.MutableBlockPos getWorldPos(int x, int y, int z);

    @Shadow
    protected abstract boolean isReplaceableByStructures(BlockState state);

    @Inject(method = "fillColumnDown", at = @At("HEAD"), cancellable = true)
    private void structureskyblock$shortColumn(WorldGenLevel level, BlockState blockState, int x, int startY, int z,
        BoundingBox chunkBB, CallbackInfo callback) {
        if (!SkyChunkGenerator.isSky(level)) return;
        callback.cancel();
        BlockPos.MutableBlockPos pos = this.getWorldPos(x, startY, z);
        if (!chunkBB.isInside(pos)) return;
        for (int placed = 0; placed < structureskyblock$SKY_COLUMN_DEPTH && this.isReplaceableByStructures(level.getBlockState(pos))
            && pos.getY() > level.getMinY() + 1; placed++) {
            level.setBlock(pos, blockState, 2);
            pos.move(Direction.DOWN);
        }
    }
}
