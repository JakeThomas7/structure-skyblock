package com.jacobthomas.structureskyblock.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Shared impact burst for thrown and seeking Ember Bombs. No health or block damage. */
final class EmberBlast {
    private EmberBlast() {}

    static void burst(ServerLevel level, Vec3 center, Entity directTarget, Entity projectile, Vec3 fallback) {
        if (directTarget != null && directTarget.isAlive() && !directTarget.isSpectator()) {
            GliderBreakerBolt.pushAway(directTarget, center, 3.0, fallback);
        }
        GliderBreakerBolt.knockbackBlast(level, center, projectile, directTarget, fallback,
            GliderBreakerBolt.BLAST_RADIUS, GliderBreakerBolt.MEDIUM_RADIUS);
        if (directTarget instanceof Mob mob && GliderBreakerBolt.isDeployedGlider(mob)) {
            GliderBreakerBolt.markGliderHit(level, mob);
            GliderBreakerBolt.damageGlider(mob, (SkyGliderMob) mob, GliderBreakerBolt.DIRECT_FRACTION);
        }
        for (Mob mob : level.getEntitiesOfClass(Mob.class,
            new AABB(center, center).inflate(GliderBreakerBolt.BLAST_RADIUS), GliderBreakerBolt::isDeployedGlider)) {
            if (mob == directTarget) continue;
            double distance = Math.sqrt(mob.getBoundingBox().distanceToSqr(center));
            if (distance > GliderBreakerBolt.BLAST_RADIUS) continue;
            boolean inner = distance <= GliderBreakerBolt.MEDIUM_RADIUS;
            GliderBreakerBolt.markGliderHit(level, mob);
            GliderBreakerBolt.damageGlider(mob, (SkyGliderMob) mob,
                inner ? GliderBreakerBolt.MEDIUM_FRACTION : GliderBreakerBolt.LOW_FRACTION);
        }
        effects(level, center, projectile.getRandom());
    }

    private static void effects(ServerLevel level, Vec3 center, RandomSource random) {
        level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        for (int i = 0; i < 72; i++) {
            Vec3 direction = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            double speed = 0.18 + random.nextDouble() * 0.38;
            var particle = switch (i % 6) {
                case 0 -> ParticleTypes.END_ROD;
                case 1, 2 -> ParticleTypes.ELECTRIC_SPARK;
                case 3, 4 -> ParticleTypes.FLAME;
                default -> ParticleTypes.SMOKE;
            };
            level.sendParticles(particle, center.x, center.y, center.z, 0,
                direction.x * speed, direction.y * speed, direction.z * speed, 1);
        }
        level.sendParticles(ParticleTypes.LARGE_SMOKE, center.x, center.y, center.z, 10, 0.45, 0.45, 0.45, 0.03);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE.value(),
            SoundSource.PLAYERS, 0.7F, 1.5F);
    }
}
