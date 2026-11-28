package com.jacobthomas.structureskyblock.mixin;

import com.jacobthomas.structureskyblock.item.GliderItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** A firework on a plain glider climbs instead of shoving the wearer along their look direction. */
@Mixin(FireworkRocketEntity.class)
public abstract class FireworkRocketEntityMixin {
    @Redirect(method = "tick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
    private void structureskyblock$liftGlider(LivingEntity wearer, Vec3 boosted) {
        double lift = GliderItem.driftLift(wearer);
        wearer.setDeltaMovement(lift > 0 ? GliderItem.fireworkLift(wearer.getDeltaMovement(), lift) : boosted);
    }
}
