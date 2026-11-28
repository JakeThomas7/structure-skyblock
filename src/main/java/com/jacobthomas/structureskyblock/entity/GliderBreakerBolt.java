package com.jacobthomas.structureskyblock.entity;

import com.jacobthomas.structureskyblock.item.GliderItem;
import com.jacobthomas.structureskyblock.item.ModItems;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Ember Puff arrow that bursts near deployed gliders instead of piercing through them. */
public final class GliderBreakerBolt extends AbstractArrow {
    static final double PROXIMITY_RADIUS = 6.0;
    static final double MEDIUM_RADIUS = 7.0;
    static final double BLAST_RADIUS = 10.0;
    /** Hunter arrows retain their original reach if hunters are enabled later. */
    private static final double HUNTER_PROXIMITY_RADIUS = 3.5;
    private static final double HUNTER_MEDIUM_RADIUS = 5.0;
    private static final double HUNTER_BLAST_RADIUS = 8.0;
    static final float DIRECT_FRACTION = 1.0F;
    static final float MEDIUM_FRACTION = 0.60F;
    static final float LOW_FRACTION = 0.20F;
    /** Let the arrow clear the player's view before the flame and smoke trail appears. */
    private static final int TRAIL_START_TICKS = 4;

    public GliderBreakerBolt(EntityType<? extends GliderBreakerBolt> type, Level level) {
        super(type, level);
    }

    public GliderBreakerBolt(Level level, LivingEntity shooter, ItemStack ammo, ItemStack weapon) {
        super(ModEntities.GLIDER_BREAKER_BOLT.get(), shooter, level, ammo, weapon);
    }

    public GliderBreakerBolt(Level level, double x, double y, double z, ItemStack ammo) {
        super(ModEntities.GLIDER_BREAKER_BOLT.get(), x, y, z, level, ammo, ItemStack.EMPTY);
    }

    @Override
    protected Collection<EntityHitResult> findHitEntities(Vec3 from, Vec3 to) {
        EntityHitResult first = this.findHitEntity(from, to);
        return first == null ? List.of() : List.of(first);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return super.canHitEntity(entity) && (isHunterBolt()
            ? entity instanceof Player player && isDeployedPlayerGlider(player)
            : entity instanceof LivingEntity);
    }

    private boolean isHunterBolt() { return this.getOwner() instanceof GliderHunter; }

    @Override
    public void tick() {
        Vec3 from = this.position();
        super.tick();
        if (this.level().isClientSide()) {
            if (!this.isRemoved()) spawnTrail(from, this.position());
            return;
        }
        if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) return;
        if (this.tickCount > 100) {
            this.discard();
            return;
        }
        Vec3 to = this.position();
        if (isHunterBolt()) {
            for (Player player : level.getEntitiesOfClass(Player.class, new AABB(from, to).inflate(HUNTER_PROXIMITY_RADIUS + 1),
                GliderBreakerBolt::isDeployedPlayerGlider)) {
                Vec3 path = to.subtract(from);
                Vec3 center = player.getBoundingBox().getCenter();
                double progress = path.lengthSqr() == 0 ? 0 : Math.clamp(center.subtract(from).dot(path) / path.lengthSqr(), 0, 1);
                Vec3 closest = from.add(path.scale(progress));
                if (player.getBoundingBox().distanceToSqr(closest) < HUNTER_PROXIMITY_RADIUS * HUNTER_PROXIMITY_RADIUS) {
                    burst(level, closest, null);
                    return;
                }
            }
            return;
        }
        Vec3 path = to.subtract(from);
        double pathLengthSqr = path.lengthSqr();
        Mob nearest = null;
        Vec3 burstAt = to;
        double nearestDistanceSqr = PROXIMITY_RADIUS * PROXIMITY_RADIUS;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(from, to).inflate(PROXIMITY_RADIUS + 1),
            GliderBreakerBolt::isDeployedGlider)) {
            Vec3 center = mob.getBoundingBox().getCenter();
            double progress = pathLengthSqr == 0 ? 0 : Math.clamp(center.subtract(from).dot(path) / pathLengthSqr, 0, 1);
            Vec3 closest = from.add(path.scale(progress));
            double distanceSqr = mob.getBoundingBox().distanceToSqr(closest);
            // Wait until the arrow reaches the target's plane; an on-course shot can still score a direct hit.
            if (progress < 1.0 && distanceSqr < nearestDistanceSqr) {
                nearest = mob;
                nearestDistanceSqr = distanceSqr;
                burstAt = closest;
            }
        }
        if (nearest != null) burst(level, burstAt, null);
    }

    private void spawnTrail(Vec3 from, Vec3 to) {
        if (this.tickCount < TRAIL_START_TICKS) return;
        Vec3 movement = to.subtract(from);
        if (movement.lengthSqr() < 0.001) return;
        Vec3 drift = movement.scale(-0.06);
        int samples = Math.min(3, this.tickCount - TRAIL_START_TICKS + 1);
        for (int i = 1; i <= samples; i++) {
            Vec3 point = from.add(movement.scale(i / 4.0));
            this.level().addParticle(ParticleTypes.FLAME, point.x, point.y, point.z,
                drift.x, drift.y + 0.01, drift.z);
            this.level().addParticle(ParticleTypes.SMOKE, point.x, point.y, point.z,
                drift.x * 0.7, drift.y * 0.7 + 0.015, drift.z * 0.7);
        }
        if (samples == 3 && this.tickCount % 2 == 0) {
            this.level().addParticle(ParticleTypes.LARGE_SMOKE, from.x, from.y, from.z,
                drift.x * 0.4, drift.y * 0.4 + 0.02, drift.z * 0.4);
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        if (!(this.level() instanceof ServerLevel level)) return;
        Entity entity = hit.getEntity();
        pushAway(entity, hit.getLocation(), 3.0, this.getDeltaMovement());
        if (!isHunterBolt() && entity instanceof Mob mob && isDeployedGlider(mob)) {
            markGliderHit(level, mob);
            damageGlider(mob, (SkyGliderMob) mob, DIRECT_FRACTION);
        } else if (isHunterBolt() && entity instanceof Player player && isDeployedPlayerGlider(player)) {
            markGliderHit(level, player);
            damagePlayerGlider(player, DIRECT_FRACTION);
        }
        burst(level, hit.getLocation(), entity);
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        if (this.level() instanceof ServerLevel level) burst(level, hit.getLocation(), null);
    }

    private void burst(ServerLevel level, Vec3 center, Entity directTarget) {
        knockbackBlast(level, center, this, directTarget, this.getDeltaMovement(),
            isHunterBolt() ? HUNTER_BLAST_RADIUS : BLAST_RADIUS,
            isHunterBolt() ? HUNTER_MEDIUM_RADIUS : MEDIUM_RADIUS);
        if (isHunterBolt()) {
            for (Player player : level.getEntitiesOfClass(Player.class, new AABB(center, center).inflate(HUNTER_BLAST_RADIUS),
                GliderBreakerBolt::isDeployedPlayerGlider)) {
                if (player == directTarget) continue;
                double distance = Math.sqrt(player.getBoundingBox().distanceToSqr(center));
                if (distance > HUNTER_BLAST_RADIUS) continue;
                markGliderHit(level, player);
                damagePlayerGlider(player, distance <= HUNTER_MEDIUM_RADIUS ? MEDIUM_FRACTION : LOW_FRACTION);
            }
            burstEffects(level, center);
            return;
        }
        for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(center, center).inflate(BLAST_RADIUS),
            GliderBreakerBolt::isDeployedGlider)) {
            if (mob == directTarget) continue;
            double distance = Math.sqrt(mob.getBoundingBox().distanceToSqr(center));
            if (distance > BLAST_RADIUS) continue;
            float fraction = distance <= MEDIUM_RADIUS ? MEDIUM_FRACTION : LOW_FRACTION;
            markGliderHit(level, mob);
            damageGlider(mob, (SkyGliderMob) mob, fraction);
        }
        burstEffects(level, center);
    }

    private void burstEffects(ServerLevel level, Vec3 center) {
        level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        for (int i = 0; i < 72; i++) {
            Vec3 direction = new Vec3(this.getRandom().nextGaussian(), this.getRandom().nextGaussian(), this.getRandom().nextGaussian()).normalize();
            double speed = 0.18 + this.getRandom().nextDouble() * 0.38;
            var particle = switch (i % 6) {
                case 0 -> ParticleTypes.END_ROD;
                case 1, 2 -> ParticleTypes.ELECTRIC_SPARK;
                case 3, 4 -> ParticleTypes.FLAME;
                default -> ParticleTypes.SMOKE;
            };
            level.sendParticles(particle,
                center.x, center.y, center.z, 0,
                direction.x * speed, direction.y * speed, direction.z * speed, 1);
        }
        level.sendParticles(ParticleTypes.LARGE_SMOKE, center.x, center.y, center.z, 10, 0.45, 0.45, 0.45, 0.03);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(),
            SoundSource.PLAYERS, 0.7F, 1.5F);
        this.discard();
    }

    static void knockbackBlast(ServerLevel level, Vec3 center, Entity projectile, Entity directTarget,
        Vec3 fallback, double radius, double innerRadius) {
        Entity owner = projectile instanceof Projectile fired ? fired.getOwner() : null;
        for (Entity entity : level.getEntitiesOfClass(Entity.class, new AABB(center, center).inflate(radius),
            candidate -> candidate != projectile && candidate != directTarget && candidate.isAlive() && !candidate.isSpectator())) {
            if (owner instanceof SkyGliderMob attacker && attacker.isFleetMember()
                && entity instanceof SkyGliderMob victim && victim.isFleetMember()) continue;
            double distance = Math.sqrt(entity.getBoundingBox().distanceToSqr(center));
            if (distance <= radius) pushAway(entity, center, distance <= innerRadius ? 2.2 : 1.3, fallback);
        }
    }

    static void pushAway(Entity entity, Vec3 center, double strength, Vec3 fallback) {
        Vec3 direction = entity.getBoundingBox().getCenter().subtract(center);
        Vec3 horizontal = new Vec3(direction.x, 0, direction.z);
        if (horizontal.lengthSqr() < 0.01) {
            horizontal = new Vec3(fallback.x, 0, fallback.z);
        }
        if (horizontal.lengthSqr() < 0.01) horizontal = new Vec3(1, 0, 0);
        horizontal = horizontal.normalize();
        entity.push(horizontal.x * strength, 0.55, horizontal.z * strength);
    }

    static void markGliderHit(ServerLevel level, LivingEntity mob) {
        level.sendParticles(ParticleTypes.CRIT, mob.getX(), mob.getY() + mob.getBbHeight() * 0.6, mob.getZ(),
            10, 0.35, 0.3, 0.35, 0.12);
    }

    static void damageGlider(Mob mob, SkyGliderMob glider, float fraction) {
        if (!mob.isFallFlying()) return;
        ItemStack stack = mob.getItemBySlot(EquipmentSlot.CHEST);
        if (!(stack.getItem() instanceof GliderItem)) return;
        int flightTime = stack.getMaxDamage() - 1;
        int wear = Math.max(1, Math.round(flightTime * fraction));
        if (stack.getDamageValue() + wear >= flightTime) {
            mob.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            glider.setGliderFlying(false);
        } else {
            stack.setDamageValue(stack.getDamageValue() + wear);
        }
    }

    private static void damagePlayerGlider(Player player, float fraction) {
        if (!isDeployedPlayerGlider(player)) return;
        ItemStack stack = player.getItemBySlot(EquipmentSlot.CHEST);
        int flightTime = stack.getMaxDamage() - 1;
        int wear = Math.max(1, Math.round(flightTime * fraction));
        if (stack.getDamageValue() + wear >= flightTime) {
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            player.stopFallFlying();
        } else {
            stack.setDamageValue(stack.getDamageValue() + wear);
        }
    }

    private static boolean isDeployedPlayerGlider(Player player) {
        return player.isAlive() && !player.isSpectator() && player.isFallFlying()
            && player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof GliderItem;
    }

    static boolean isDeployedGlider(Mob mob) {
        return mob instanceof SkyGliderMob && mob.isAlive() && mob.isFallFlying()
            && mob.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof GliderItem;
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(ModItems.GLIDER_BREAKER_BOLT.get());
    }

}
