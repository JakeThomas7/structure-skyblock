package com.jacobthomas.structureskyblock.entity;

import com.jacobthomas.structureskyblock.item.EmberPuffItem;
import com.jacobthomas.structureskyblock.item.GliderItem;
import com.jacobthomas.structureskyblock.item.RedstoneBottleItem;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Bomber flight: approach high, drop TNT, line up over the target's platform, then dive as a creeper.
 */
public final class GliderCreeperFlight {
    private enum Phase {
        INBOUND,
        APPROACH,
        BOMBING,
        ALIGN,
        DIVE,
        GROUNDED
    }

    private static final int BOOST_CHARGES = 5;
    private static final int BOOST_REFILL_TICKS = 60;
    private static final double OPEN_FALL_DISTANCE = 3;
    private static final double APPROACH_HEIGHT = 16;
    private static final double DROP_RANGE = 10;
    private static final int TNT_FUSE = 40;
    private static final int BOMB_GAP_TICKS = 12;
    private static final double DIVE_HEIGHT = 10;
    private static final double DIVE_ALIGNMENT = 1.75;
    private static final double MAX_YAW_TURN = 10;
    private static final double PUFF_WHEN_BELOW = 3;

    private final Creeper creeper;
    private final SkyGliderMob glider;
    private Phase phase = Phase.APPROACH;
    private int boostCharges = BOOST_CHARGES;
    private int burnTicks;
    private boolean redstoneBoosts;
    private int bombCount = 2;
    private int bombsLeft = 2;
    private int bombCooldown;
    private @Nullable Vec3 patrolCenter;
    private @Nullable UUID fleetTarget;

    public <T extends Creeper & SkyGliderMob> GliderCreeperFlight(T creeper) {
        this.creeper = creeper;
        this.glider = creeper;
    }

    public void setPatrolCenter(Vec3 center) {
        this.patrolCenter = center;
    }

    public void setRedstoneBoosts(boolean redstoneBoosts) {
        this.redstoneBoosts = redstoneBoosts;
    }

    public void beginInbound() {
        this.phase = Phase.INBOUND;
    }

    public void setFleetTarget(ServerPlayer player) {
        this.fleetTarget = player.getUUID();
    }

    public void setBombCount(int count) {
        this.bombCount = count;
        this.bombsLeft = count;
    }

    public boolean isGrounded() {
        return this.phase == Phase.GROUNDED;
    }

    public void startGrounded() {
        this.phase = Phase.GROUNDED;
        this.glider.setGliderFlying(false);
    }

    public void tick() {
        if (!(this.creeper.level() instanceof ServerLevel level)) return;
        if (this.phase == Phase.GROUNDED) {
            boolean falling = !this.creeper.onGround() && this.creeper.getDeltaMovement().y < 0
                && this.creeper.fallDistance > OPEN_FALL_DISTANCE;
            if (falling && this.creeper.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof GliderItem) {
                this.phase = Phase.APPROACH;
                this.glider.setGliderFlying(true);
                this.creeper.setDeltaMovement(this.creeper.getDeltaMovement().x, 0.08, this.creeper.getDeltaMovement().z);
            } else if (this.glider.isFleetMember()) {
                LivingEntity target = focus(level);
                if (target instanceof Player player && !player.isCreative()) this.creeper.setTarget(target);
            }
            return;
        }
        if (this.patrolCenter == null) this.patrolCenter = this.creeper.position();
        if (this.creeper.onGround() && this.phase != Phase.DIVE) this.boostCharges = BOOST_CHARGES;
        if (this.creeper.isFallFlying()) this.creeper.getNavigation().stop();

        if (!this.creeper.isFallFlying()) {
            if (this.phase == Phase.DIVE) {
                tickDive(level);
                return;
            }
            boolean falling = !this.creeper.onGround() && this.creeper.getDeltaMovement().y < 0
                && this.creeper.fallDistance > OPEN_FALL_DISTANCE;
            if (falling && this.creeper.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof GliderItem) {
                this.glider.setGliderFlying(true);
            }
            return;
        }

        if (this.creeper.tickCount % BOOST_REFILL_TICKS == 0 && this.boostCharges < BOOST_CHARGES) this.boostCharges++;
        if (this.bombCooldown > 0) this.bombCooldown--;

        LivingEntity focus = focus(level);
        switch (this.phase) {
            case INBOUND -> tickInbound(level, focus);
            case APPROACH -> tickApproach(level, focus);
            case BOMBING -> tickBombing(level, focus);
            case ALIGN -> tickAlign(level, focus);
            case DIVE -> tickDive(level);
            case GROUNDED -> {}
        }
    }

    public void steer() {
        if (!this.creeper.isFallFlying() || this.creeper.level().isClientSide()) return;
        float want = desiredYaw();
        float turned = this.creeper.getYRot() + Mth.clamp(Mth.wrapDegrees(want - this.creeper.getYRot()),
            (float) -MAX_YAW_TURN, (float) MAX_YAW_TURN);
        this.creeper.setYRot(turned);
        this.creeper.setYBodyRot(turned);
        this.creeper.setYHeadRot(turned);
    }

    private @Nullable LivingEntity focus(ServerLevel level) {
        if (this.fleetTarget != null) {
            Player player = level.getPlayerByUUID(this.fleetTarget);
            if (player != null && player.isAlive() && !player.isSpectator()) return player;
        }
        LivingEntity target = this.creeper.getTarget();
        if (target != null) return target;
        var player = level.getNearestPlayer(this.creeper, 256.0);
        return player != null && !player.isSpectator() ? player : null;
    }

    private void tickInbound(ServerLevel level, @Nullable LivingEntity focus) {
        if (focus == null) {
            holdAltitude(level, this.patrolCenter != null ? this.patrolCenter.y : this.creeper.getY());
            return;
        }
        double sideways = horizontal(focus);
        if (sideways <= 64) {
            this.phase = Phase.APPROACH;
            return;
        }
        holdAltitude(level, focus.getY() + APPROACH_HEIGHT);
    }

    private void tickApproach(ServerLevel level, @Nullable LivingEntity focus) {
        if (focus == null) {
            holdAltitude(level, this.patrolCenter != null ? this.patrolCenter.y : this.creeper.getY());
            return;
        }
        holdAltitude(level, focus.getY() + APPROACH_HEIGHT);
        if (horizontal(focus) <= DROP_RANGE && this.creeper.getY() >= focus.getY() + APPROACH_HEIGHT - 4) {
            this.phase = Phase.BOMBING;
            this.bombsLeft = this.bombCount;
            this.bombCooldown = 0;
        }
    }

    private void tickBombing(ServerLevel level, @Nullable LivingEntity focus) {
        if (focus != null) holdAltitude(level, focus.getY() + APPROACH_HEIGHT);
        if (this.bombsLeft > 0 && this.bombCooldown == 0) {
            dropTnt(level);
            this.bombsLeft--;
            this.bombCooldown = BOMB_GAP_TICKS;
        }
        if (this.bombsLeft <= 0 && this.bombCooldown == 0) {
            this.phase = Phase.ALIGN;
        }
    }

    private void tickAlign(ServerLevel level, @Nullable LivingEntity focus) {
        if (focus == null) {
            holdAltitude(level, this.patrolCenter != null ? this.patrolCenter.y : this.creeper.getY());
            return;
        }
        holdAltitude(level, focus.getY() + DIVE_HEIGHT);
        // Dropping from the former 22-block loop missed small sky platforms and sent creepers into the void.
        if (focus.onGround() && horizontal(focus) <= DIVE_ALIGNMENT
            && this.creeper.getY() >= focus.getY() + DIVE_HEIGHT - 2
            && this.creeper.getY() <= focus.getY() + DIVE_HEIGHT + 5) {
            this.phase = Phase.DIVE;
            this.glider.setGliderFlying(false);
            this.creeper.setDeltaMovement(0, -0.2, 0);
        }
    }

    private void tickDive(ServerLevel level) {
        if (this.creeper.onGround()) {
            this.phase = Phase.GROUNDED;
            LivingEntity target = focus(level);
            if (target != null) this.creeper.setTarget(target);
            return;
        }
        LivingEntity focus = focus(level);
        if ((focus != null && this.creeper.getY() < focus.getY() - 4)
            || this.creeper.getY() < level.getMinY() + 16) {
            this.phase = Phase.ALIGN;
            this.glider.setGliderFlying(true);
            this.creeper.setDeltaMovement(0, 0.1, 0);
            return;
        }
        if (focus != null) {
            Vec3 to = focus.position().subtract(this.creeper.position());
            if (to.horizontalDistanceSqr() > 1.0E-4) {
                float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90;
                this.creeper.setYRot(yaw);
                this.creeper.setYBodyRot(yaw);
            }
            // Control the drift instead of accumulating horizontal speed past a narrow platform.
            Vec3 motion = this.creeper.getDeltaMovement();
            double dx = Mth.clamp((focus.getX() - this.creeper.getX()) * 0.2, -0.18, 0.18);
            double dz = Mth.clamp((focus.getZ() - this.creeper.getZ()) * 0.2, -0.18, 0.18);
            this.creeper.setDeltaMovement(dx, Math.min(motion.y, -0.25), dz);

            return;
        }
    }

    private void dropTnt(ServerLevel level) {
        PrimedTnt tnt = new PrimedTnt(level, this.creeper.getX(), this.creeper.getY() - 0.5, this.creeper.getZ(), this.creeper);
        tnt.setFuse(TNT_FUSE);
        tnt.setDeltaMovement(0, -0.1, 0);
        level.addFreshEntity(tnt);
    }

    private float desiredYaw() {
        LivingEntity focus = this.creeper.level() instanceof ServerLevel level ? focus(level) : this.creeper.getTarget();
        if (focus != null) return yawToward(focus.position().subtract(this.creeper.position()));
        return this.creeper.getYRot();
    }

    private double horizontal(LivingEntity focus) {
        return Math.hypot(focus.getX() - this.creeper.getX(), focus.getZ() - this.creeper.getZ());
    }

    private void holdAltitude(ServerLevel level, double wantY) {
        if (this.burnTicks > 0) {
            if (this.creeper.getY() >= wantY - 1) {
                this.burnTicks = 0;
                return;
            }
            if (this.redstoneBoosts) RedstoneBottleItem.burnTick(this.creeper, this.burnTicks--);
            else EmberPuffItem.burnTick(this.creeper, this.burnTicks--);
            return;
        }
        if (wantY - this.creeper.getY() > PUFF_WHEN_BELOW && this.boostCharges > 0) {
            this.boostCharges--;
            if (this.redstoneBoosts) {
                this.burnTicks = RedstoneBottleItem.BURN_TICKS;
                RedstoneBottleItem.playBoostSound(level, this.creeper, this.creeper.getSoundSource());
            } else {
                this.burnTicks = EmberPuffItem.BURN_TICKS;
                EmberPuffItem.playPuffSound(level, this.creeper, this.creeper.getSoundSource());
            }
        } else if (this.creeper.getY() > wantY + 3) {
            Vec3 motion = this.creeper.getDeltaMovement();
            double excess = this.creeper.getY() - wantY;
            double sink = Mth.clamp(excess * 0.035, 0.02, 0.12);
            this.creeper.setDeltaMovement(motion.x, Math.min(motion.y, -sink), motion.z);
        }
    }

    private float yawToward(Vec3 dir) {
        if (dir.horizontalDistanceSqr() < 1.0E-6) return this.creeper.getYRot();
        return (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90;
    }
}
