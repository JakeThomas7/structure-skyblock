package com.jacobthomas.structureskyblock.entity;

import com.jacobthomas.structureskyblock.item.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A throwable iron ball filled with embers. On impact it bursts against deployed gliders
 * with the same direct and splash wear as an Ember Puff Arrow.
 */
public final class ThrownEmberBomb extends ThrowableItemProjectile {
    /** Let the projectile show a flame and smoke trail after a few ticks of flight. */
    private static final int TRAIL_START_TICKS = 3;

    public ThrownEmberBomb(EntityType<? extends ThrownEmberBomb> type, Level level) {
        super(type, level);
    }

    public ThrownEmberBomb(Level level, LivingEntity thrower, ItemStack stack) {
        super(ModEntities.THROWN_EMBER_BOMB.get(), thrower, level, stack);
    }

    public ThrownEmberBomb(Level level, double x, double y, double z, ItemStack stack) {
        super(ModEntities.THROWN_EMBER_BOMB.get(), x, y, z, level, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.EMBER_BOMB.get();
    }

    @Override
    public void tick() {
        Vec3 from = this.position();
        super.tick();
        if (this.level().isClientSide()) {
            if (!this.isRemoved() && this.tickCount >= TRAIL_START_TICKS) spawnTrail();
            return;
        }
        if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) return;

        Vec3 to = this.position();
        Vec3 path = to.subtract(from);
        double pathLengthSqr = path.lengthSqr();
        double nearestDistanceSqr = GliderBreakerBolt.PROXIMITY_RADIUS * GliderBreakerBolt.PROXIMITY_RADIUS;
        Vec3 burstAt = null;
        for (Mob mob : level.getEntitiesOfClass(Mob.class,
            new AABB(from, to).inflate(GliderBreakerBolt.PROXIMITY_RADIUS + 1), GliderBreakerBolt::isDeployedGlider)) {
            Vec3 center = mob.getBoundingBox().getCenter();
            double progress = pathLengthSqr == 0 ? 0 : Math.clamp(center.subtract(from).dot(path) / pathLengthSqr, 0, 1);
            Vec3 closest = from.add(path.scale(progress));
            double distanceSqr = mob.getBoundingBox().distanceToSqr(closest);
            // A throw aimed directly at a rider can still reach them before the near-miss burst.
            if (progress < 1.0 && distanceSqr < nearestDistanceSqr) {
                nearestDistanceSqr = distanceSqr;
                burstAt = closest;
            }
        }
        if (burstAt != null) {
            EmberBlast.burst(level, burstAt, null, this, this.getDeltaMovement());
            this.discard();
        }
    }

    private void spawnTrail() {
        Vec3 pos = this.position();
        this.level().addParticle(ParticleTypes.SMOKE, pos.x, pos.y, pos.z, 0, 0, 0);
        if (this.tickCount % 3 == 0) {
            this.level().addParticle(ParticleTypes.SMALL_FLAME, pos.x, pos.y, pos.z, 0, 0, 0);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (this.level() instanceof ServerLevel serverLevel) {
            EmberBlast.burst(serverLevel, result.getLocation(), result.getEntity(), this, this.getDeltaMovement());
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level() instanceof ServerLevel serverLevel) {
            EmberBlast.burst(serverLevel, result.getLocation(), null, this, this.getDeltaMovement());
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!this.level().isClientSide()) {
            this.discard();
        }
    }

}
