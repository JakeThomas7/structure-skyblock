package com.jacobthomas.structureskyblock.entity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;

/** Bomber TNT and fleet attacks never damage another fleet member. */
public final class FleetFriendlyFire {
    private FleetFriendlyFire() {}

    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof SkyGliderMob victim) || !victim.isFleetMember()) return;

        Entity attacker = event.getSource().getEntity();
        if (attacker == null) attacker = event.getSource().getDirectEntity();
        if (attacker instanceof PrimedTnt tnt) attacker = tnt.getOwner();
        if (attacker instanceof Projectile projectile) attacker = projectile.getOwner();

        if (attacker instanceof GliderCreeper
            || attacker instanceof SkyGliderMob fleetMob && fleetMob.isFleetMember()) {
            event.setCanceled(true);
        }
    }

    public static void onExplosionKnockback(ExplosionKnockbackEvent event) {
        if (!(event.getAffectedEntity() instanceof SkyGliderMob victim) || !victim.isFleetMember()) return;
        Entity attacker = event.getExplosion().getIndirectSourceEntity();
        if (attacker instanceof GliderCreeper
            || attacker instanceof SkyGliderMob fleetMob && fleetMob.isFleetMember()) {
            event.setKnockbackVelocity(Vec3.ZERO);
        }
    }
}
