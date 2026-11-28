package com.jacobthomas.structureskyblock.mixin;

import com.jacobthomas.structureskyblock.item.GliderItem;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A drifting rider hangs upright under the canopy instead of lying flat like an elytra flyer. */
@Mixin(Player.class)
public abstract class PlayerMixin {
    @Inject(method = "getDesiredPose", at = @At("RETURN"), cancellable = true)
    private void structureskyblock$hangUpright(CallbackInfoReturnable<Pose> callback) {
        if (callback.getReturnValue() == Pose.FALL_FLYING && GliderItem.isDrifting((Player) (Object) this)) {
            callback.setReturnValue(Pose.STANDING);
        }
    }
}
