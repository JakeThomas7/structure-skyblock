package com.jacobthomas.structureskyblock.entity;

import com.jacobthomas.structureskyblock.item.ModItems;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Hand-thrown bomb that flies straight until a deployed raider glider enters its forward scan. */
public final class SeekingEmberPuffBomb extends ThrowableItemProjectile {
    private static final double SEEK_RADIUS = 16.0;
    private static final double HIT_RADIUS = 1.5;
    private static final int MAX_FLIGHT_TICKS = 200;
    public static final float FLIGHT_SPEED = 1.0F;
    private static final double TURN_WEIGHT = 0.45;

    private Mob target;

    public SeekingEmberPuffBomb(EntityType<? extends SeekingEmberPuffBomb> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    public SeekingEmberPuffBomb(Level level, LivingEntity shooter, ItemStack stack) {
        super(ModEntities.SEEKING_EMBER_PUFF_BOMB.get(), shooter, level, stack);
        this.setNoGravity(true);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.SEEKING_EMBER_PUFF_BOMB.get();
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && entity instanceof LivingEntity;
    }

    @Override
    public void tick() {
        Vec3 from = this.position();
        if (this.level() instanceof ServerLevel level) {
            if (!validTarget(this.target)) this.target = acquireTarget(level);
            if (this.target != null) steerToward(this.target);
        }
        super.tick();
        if (this.level().isClientSide()) {
            if (!this.isRemoved() && this.tickCount >= 2) trail(from, this.position());
            return;
        }
        if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) return;
        if (this.tickCount > MAX_FLIGHT_TICKS) {
            this.discard();
            return;
        }
        if (validTarget(this.target)) {
            Vec3 to = this.position();
            Vec3 path = to.subtract(from);
            Vec3 center = this.target.getBoundingBox().getCenter();
            double progress = path.lengthSqr() == 0 ? 0
                : Math.clamp(center.subtract(from).dot(path) / path.lengthSqr(), 0, 1);
            Vec3 closest = from.add(path.scale(progress));
            if (this.target.getBoundingBox().distanceToSqr(closest) <= HIT_RADIUS * HIT_RADIUS) {
                EmberBlast.burst(level, closest, this.target, this, this.getDeltaMovement());
                this.discard();
            }
        }
    }

    private Mob acquireTarget(ServerLevel level) {
        Vec3 motion = this.getDeltaMovement();
        if (motion.lengthSqr() < 0.001) return null;
        Mob nearest = null;
        double nearestDistanceSqr = SEEK_RADIUS * SEEK_RADIUS;
        for (Mob mob : level.getEntitiesOfClass(Mob.class,
            new AABB(this.position(), this.position()).inflate(SEEK_RADIUS), GliderBreakerBolt::isDeployedGlider)) {
            Vec3 offset = mob.getBoundingBox().getCenter().subtract(this.position());
            double distanceSqr = offset.lengthSqr();
            if (distanceSqr < nearestDistanceSqr && offset.dot(motion) > 0) {
                nearest = mob;
                nearestDistanceSqr = distanceSqr;
            }
        }
        return nearest;
    }

    private static boolean validTarget(Mob mob) {
        return mob != null && GliderBreakerBolt.isDeployedGlider(mob);
    }

    private void steerToward(Mob mob) {
        Vec3 toward = mob.getBoundingBox().getCenter().subtract(this.position());
        if (toward.lengthSqr() < 0.001) return;
        Vec3 current = this.getDeltaMovement();
        Vec3 desired = toward.normalize().scale(FLIGHT_SPEED);
        Vec3 blended = current.scale(1 - TURN_WEIGHT).add(desired.scale(TURN_WEIGHT));
        if (blended.lengthSqr() > 0.001) this.setDeltaMovement(blended.normalize().scale(FLIGHT_SPEED));
    }

    private void trail(Vec3 from, Vec3 to) {
        Vec3 center = from.add(to).scale(0.5);
        this.level().addParticle(DustParticleOptions.REDSTONE, center.x, center.y, center.z, 0, 0, 0);
        this.level().addParticle(DustParticleOptions.REDSTONE, from.x, from.y, from.z, 0, 0, 0);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (this.level() instanceof ServerLevel level) {
            EmberBlast.burst(level, hit.getLocation(), hit.getEntity(), this, this.getDeltaMovement());
            this.discard();
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        if (this.level() instanceof ServerLevel level) {
            EmberBlast.burst(level, hit.getLocation(), null, this, this.getDeltaMovement());
            this.discard();
        }
    }
}
