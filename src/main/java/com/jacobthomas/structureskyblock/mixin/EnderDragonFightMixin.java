package com.jacobthomas.structureskyblock.mixin;

import com.jacobthomas.structureskyblock.world.SkyChunkGenerator;
import com.jacobthomas.structureskyblock.world.SkyKind;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.TheEndPortalBlockEntity;
import net.minecraft.world.level.block.state.pattern.BlockPattern;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.dimension.end.EnderDragonFight;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The sky End has no island, so the vanilla heightmap puts the exit portal and dragon egg in the void. Park them on a
 * fixed podium among the end cities. The early return gate beside the arrival platform must not count as the fight's
 * exit portal, or the fight thinks the dragon is already dead.
 */
@Mixin(EnderDragonFight.class)
public abstract class EnderDragonFightMixin {
    /** Above the central city's floor (y=32) and under the dragon's holding pattern (y=128). */
    @Unique
    private static final BlockPos SKY_PODIUM = new BlockPos(0, 64, 0);
    /** Ignore end portals farther than this (the arrival return gate sits around x=104). */
    @Unique
    private static final int SKY_PORTAL_RANGE = 40;

    @Shadow
    private ServerLevel level;
    @Shadow
    private BlockPos origin;
    @Shadow
    private @Nullable BlockPos exitPortalLocation;
    @Shadow
    private boolean dragonKilled;
    @Shadow
    private boolean hasPreviouslyKilledDragon;
    @Shadow
    private boolean needsStateScanning;
    @Shadow
    @Final
    private BlockPattern exitPortalPattern;

    /** Undo a fight that was marked finished only because of the arrival return portal. */
    @Inject(method = "tick", at = @At("HEAD"))
    private void structureskyblock$unpoisonFight(CallbackInfo callback) {
        if (!structureskyblock$isSkyEnd()) return;
        if (!this.hasPreviouslyKilledDragon || !this.dragonKilled) return;
        if (structureskyblock$hasPortalNearOrigin()) return;
        this.hasPreviouslyKilledDragon = false;
        this.dragonKilled = false;
        this.needsStateScanning = true;
        if (this.exitPortalLocation != null && !structureskyblock$nearOrigin(this.exitPortalLocation)) {
            this.exitPortalLocation = null;
        }
        structureskyblock$markDirty();
    }

    @Inject(method = "spawnExitPortal", at = @At("HEAD"))
    private void structureskyblock$skyPodium(boolean activated, CallbackInfo callback) {
        if (structureskyblock$isSkyEnd() && (this.exitPortalLocation == null || !structureskyblock$nearOrigin(this.exitPortalLocation))) {
            this.exitPortalLocation = SKY_PODIUM;
        }
    }

    @Inject(method = "hasActiveExitPortal", at = @At("HEAD"), cancellable = true)
    private void structureskyblock$skyActivePortal(CallbackInfoReturnable<Boolean> callback) {
        if (!structureskyblock$isSkyEnd()) return;
        callback.setReturnValue(structureskyblock$hasPortalNearOrigin());
    }

    @Inject(method = "findExitPortal", at = @At("HEAD"), cancellable = true)
    private void structureskyblock$skyFindPortal(CallbackInfoReturnable<BlockPattern.@Nullable BlockPatternMatch> callback) {
        if (!structureskyblock$isSkyEnd()) return;
        int chunkRange = (SKY_PORTAL_RANGE >> 4) + 1;
        for (int x = -chunkRange; x <= chunkRange; x++) {
            for (int z = -chunkRange; z <= chunkRange; z++) {
                LevelChunk chunk = this.level.getChunk(x, z);
                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    if (!(blockEntity instanceof TheEndPortalBlockEntity)) continue;
                    if (!structureskyblock$nearOrigin(blockEntity.getBlockPos())) continue;
                    BlockPattern.BlockPatternMatch match = this.exitPortalPattern.find(this.level, blockEntity.getBlockPos());
                    if (match == null) continue;
                    if (this.exitPortalLocation == null) {
                        this.exitPortalLocation = match.getBlock(3, 3, 3).getPos();
                        structureskyblock$markDirty();
                    }
                    callback.setReturnValue(match);
                    return;
                }
            }
        }
        for (int y = SKY_PODIUM.getY() + 8; y >= SKY_PODIUM.getY() - 8; y--) {
            BlockPattern.BlockPatternMatch match = this.exitPortalPattern.find(this.level, new BlockPos(SKY_PODIUM.getX(), y, SKY_PODIUM.getZ()));
            if (match == null) continue;
            if (this.exitPortalLocation == null) {
                this.exitPortalLocation = match.getBlock(3, 3, 3).getPos();
                structureskyblock$markDirty();
            }
            callback.setReturnValue(match);
            return;
        }
        callback.setReturnValue(null);
    }

    @Redirect(method = "setDragonKilled", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerLevel;getHeightmapPos(Lnet/minecraft/world/level/levelgen/Heightmap$Types;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/BlockPos;"))
    private BlockPos structureskyblock$eggOnPodium(ServerLevel level, Heightmap.Types type, BlockPos pos) {
        if (structureskyblock$isSkyEnd()) {
            BlockPos portal = this.exitPortalLocation != null && structureskyblock$nearOrigin(this.exitPortalLocation)
                ? this.exitPortalLocation : SKY_PODIUM;
            return portal.above(4);
        }
        return level.getHeightmapPos(type, pos);
    }

    @Unique
    private boolean structureskyblock$hasPortalNearOrigin() {
        int chunkRange = (SKY_PORTAL_RANGE >> 4) + 1;
        for (int x = -chunkRange; x <= chunkRange; x++) {
            for (int z = -chunkRange; z <= chunkRange; z++) {
                LevelChunk chunk = this.level.getChunk(x, z);
                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    if (blockEntity instanceof TheEndPortalBlockEntity && structureskyblock$nearOrigin(blockEntity.getBlockPos())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Unique
    private boolean structureskyblock$nearOrigin(BlockPos pos) {
        return Mth.square(pos.getX() - this.origin.getX()) + Mth.square(pos.getZ() - this.origin.getZ())
            <= SKY_PORTAL_RANGE * SKY_PORTAL_RANGE;
    }

    @Unique
    private boolean structureskyblock$isSkyEnd() {
        return this.level.getChunkSource().getGenerator() instanceof SkyChunkGenerator sky && sky.kind() == SkyKind.END;
    }

    @Unique
    private void structureskyblock$markDirty() {
        ((SavedData) (Object) this).setDirty();
    }
}
