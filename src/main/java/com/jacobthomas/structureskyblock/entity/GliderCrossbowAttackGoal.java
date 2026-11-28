package com.jacobthomas.structureskyblock.entity;

import java.util.EnumSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ChargedProjectiles;

/**
 * Crossbow goal for glider raiders. Vanilla's version waits on ground pathfinding before it will charge, which never
 * finishes while {@link GliderMobFlight} holds the navigation stopped — so they circle forever without shooting.
 */
public class GliderCrossbowAttackGoal<T extends Mob & CrossbowAttackMob> extends Goal {
    private final T mob;
    private final float attackRadiusSqr;
    private CrossbowState state = CrossbowState.UNCHARGED;
    private int seeTime;
    private int attackDelay;

    public GliderCrossbowAttackGoal(T mob, float attackRadius) {
        this.mob = mob;
        this.attackRadiusSqr = attackRadius * attackRadius;
        this.setFlags(EnumSet.of(Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return this.hasTarget() && this.isHoldingCrossbow();
    }

    @Override
    public boolean canContinueToUse() {
        return this.canUse();
    }

    @Override
    public void stop() {
        this.seeTime = 0;
        this.state = CrossbowState.UNCHARGED;
        this.mob.setAggressive(false);
        this.mob.setChargingCrossbow(false);
        if (this.mob.isUsingItem()) {
            this.mob.stopUsingItem();
            this.mob.getUseItem().set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY);
        }
        // Do not clear the target — vanilla's crossbow goal does, which drops aggro mid-fight in the sky.
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = this.mob.getTarget();
        if (target == null) return;

        boolean hasLineOfSight = this.mob.getSensing().hasLineOfSight(target);
        if (hasLineOfSight) this.seeTime = Math.min(this.seeTime + 1, 40);
        else this.seeTime = Math.max(this.seeTime - 1, 0);

        double distanceSqr = this.mob.distanceToSqr(target);
        boolean inRange = distanceSqr <= this.attackRadiusSqr && this.seeTime >= 5;
        this.mob.getLookControl().setLookAt(target, 40.0F, 40.0F);
        this.mob.setAggressive(inRange);

        switch (this.state) {
            case UNCHARGED -> {
                if (inRange) {
                    this.mob.startUsingItem(ProjectileUtil.getWeaponHoldingHand(this.mob, item -> item instanceof CrossbowItem));
                    this.state = CrossbowState.CHARGING;
                    this.mob.setChargingCrossbow(true);
                }
            }
            case CHARGING -> {
                if (!this.mob.isUsingItem()) {
                    this.state = CrossbowState.UNCHARGED;
                    this.mob.setChargingCrossbow(false);
                    return;
                }
                ItemStack useItem = this.mob.getUseItem();
                if (this.mob.getTicksUsingItem() >= CrossbowItem.getChargeDuration(useItem, this.mob)) {
                    this.mob.releaseUsingItem();
                    this.state = CrossbowState.CHARGED;
                    this.attackDelay = 12 + this.mob.getRandom().nextInt(12);
                    this.mob.setChargingCrossbow(false);
                }
            }
            case CHARGED -> {
                this.attackDelay--;
                if (this.attackDelay <= 0) this.state = CrossbowState.READY_TO_ATTACK;
            }
            case READY_TO_ATTACK -> {
                if (hasLineOfSight && distanceSqr <= this.attackRadiusSqr) {
                    this.mob.performRangedAttack(target, 1.0F);
                    this.state = CrossbowState.UNCHARGED;
                } else if (!inRange) {
                    this.state = CrossbowState.UNCHARGED;
                }
            }
        }
    }

    private boolean hasTarget() {
        LivingEntity target = this.mob.getTarget();
        return target != null && target.isAlive();
    }

    private boolean isHoldingCrossbow() {
        return this.mob.isHolding(stack -> stack.getItem() instanceof CrossbowItem);
    }

    private enum CrossbowState {
        UNCHARGED,
        CHARGING,
        CHARGED,
        READY_TO_ATTACK
    }
}
