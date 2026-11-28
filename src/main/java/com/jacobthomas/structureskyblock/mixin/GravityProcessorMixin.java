package com.jacobthomas.structureskyblock.mixin;

import com.jacobthomas.structureskyblock.world.SkyChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.structure.templatesystem.GravityProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Village streets are generated on flat stand-in ground and then lifted with the rest of the village. Vanilla drops each
 * path block onto the heightmap; in the sky the generated height already lines up with the houses' ground level.
 */
@Mixin(GravityProcessor.class)
public abstract class GravityProcessorMixin {
    @Inject(method = "processBlock", at = @At("HEAD"), cancellable = true)
    private void structureskyblock$keepLiftedHeight(LevelReader level, BlockPos targetPosition, BlockPos referencePos,
        BlockPos templateRelativePos, StructureTemplate.StructureBlockInfo processedBlockInfo, StructurePlaceSettings settings,
        CallbackInfoReturnable<StructureTemplate.StructureBlockInfo> callback) {
        if (SkyChunkGenerator.isSky(level)) callback.setReturnValue(processedBlockInfo);
    }
}
