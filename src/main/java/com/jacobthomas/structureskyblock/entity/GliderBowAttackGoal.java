package com.jacobthomas.structureskyblock.entity;

import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.Items;

/** Fires from a glider without waiting for ground navigation to finish. */
final class GliderBowAttackGoal extends Goal {
    private final GliderSkeleton skeleton;
    private final int interval;
    private final int shotsPerBurst;
    private final int reloadInterval;
    private int cooldown;
    private int shotsInBurst;

    GliderBowAttackGoal(GliderSkeleton skeleton, int interval) {
        this(skeleton, interval, 1, interval);
    }

    GliderBowAttackGoal(GliderSkeleton skeleton, int interval, int shotsPerBurst, int reloadInterval) {
        this.skeleton = skeleton;
        this.interval = interval;
        this.shotsPerBurst = shotsPerBurst;
        this.reloadInterval = reloadInterval;
        this.setFlags(EnumSet.of(Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = this.skeleton.getTarget();
        return target != null && target.isAlive() && this.skeleton.getMainHandItem().is(Items.BOW);
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = this.skeleton.getTarget();
        if (target == null) return;
        if (this.cooldown > 0) this.cooldown--;
        this.skeleton.getLookControl().setLookAt(target, 40.0F, 40.0F);
        if (this.cooldown == 0 && this.skeleton.distanceToSqr(target) <= 32 * 32
            && this.skeleton.getSensing().hasLineOfSight(target)) {
            this.skeleton.performRangedAttack(target, 1.0F);
            this.shotsInBurst++;
            if (this.shotsInBurst >= this.shotsPerBurst) {
                this.shotsInBurst = 0;
                this.cooldown = this.reloadInterval;
            } else {
                this.cooldown = this.interval;
            }
        }
    }
}
