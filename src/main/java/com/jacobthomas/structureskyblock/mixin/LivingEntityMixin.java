package com.jacobthomas.structureskyblock.mixin;

import com.jacobthomas.structureskyblock.item.GliderItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Plain gliders drift instead of using elytra physics, so pitch never turns height into speed. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "updateFallFlyingMovement", at = @At("HEAD"), cancellable = true)
    private void structureskyblock$drift(Vec3 movement, CallbackInfoReturnable<Vec3> callback) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (GliderItem.isDrifting(self)) callback.setReturnValue(GliderItem.drift(self, movement));
    }
}
