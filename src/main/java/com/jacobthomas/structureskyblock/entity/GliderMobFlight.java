package com.jacobthomas.structureskyblock.entity;

import com.jacobthomas.structureskyblock.item.EmberPuffItem;
import com.jacobthomas.structureskyblock.item.GliderItem;
import com.jacobthomas.structureskyblock.item.RedstoneBottleItem;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Shared sky flight for glider raiders. Idle paths wander a spawn area. Against a landed target, skeletons circle
 * beside you and swoop to shoot, while zombies set up a wide spear dive. Against an airborne target both just chase.
 */
public final class GliderMobFlight {
    public enum CombatStyle {
        /** Stay beside, circle, briefly dive to shoot — only while the target is on the ground. */
        SKY_CIRCLE,
        /** Hold a wide flank, then commit a long dive for a spear hit and break away — ground targets only. */
        SPEAR_DIVE,
        /** Watch the assigned player from a wide orbit, then pursue only when their glider opens. */
        HUNTER
    }

    /** Starting boosts; they burn these, then slowly recover so fights don't end as void drops. */
    private static final int BOOST_CHARGES = 5;
    private static final double PUFF_WHEN_BELOW = 4;
    private static final double MAX_YAW_TURN = 8;
    private static final double CHASE_YAW_TURN = 12;
    private static final double LAND_RANGE = 3;
    private static final double LAND_MAX_DROP = 6;
    private static final int LANDING_TICKS = 40;
    private static final double OPEN_FALL_DISTANCE = 3;
    /** Wide enough to read from the side; low so shots come across, not from overhead. */
    private static final double CIRCLE_RADIUS = 16;
    private static final double HUNTER_RADIUS = 38;
    private static final double CIRCLE_HEIGHT = 2;
    private static final int SWOOP_MIN_TICKS = 25;
    private static final int SWOOP_MAX_TICKS = 50;
    private static final int CIRCLE_BEFORE_SWOOP = 40;
    private static final int BOOST_REFILL_TICKS = 60;
    private static final double PATH_LOOK_AHEAD = 0.45;
    private static final double CHASE_AIM_ABOVE = 0.5;
    /** Puff sooner while chasing so descent does not drop them under an airborne player. */
    private static final double CHASE_PUFF_WHEN_BELOW = 2;
    /** Hand off from the far-out fleet approach to normal combat once inside follow range. */
    private static final double INBOUND_HANDOFF = 50;
    private static final double INBOUND_AIM_ABOVE = 8;
    private static final double INBOUND_YAW_TURN = 10;

    private static final double SPEAR_SETUP_RADIUS = 36;
    /** Extra height at dive start so a normal glide arrives a little above the player. */
    private static final double SPEAR_AIM_ABOVE = 2.5;
    /** Approx. height lost per block of horizontal travel while diving (descent / drift). */
    private static final double SPEAR_SLOPE = 0.14;
    private static final double SPEAR_SETUP_CLEARANCE = 4;
    private static final double SPEAR_DIVE_START_MIN = 24;
    private static final double SPEAR_DIVE_START_MAX = 44;
    private static final double SPEAR_TOO_CLOSE = 18;
    private static final double SPEAR_STRIKE_RANGE = 5.5;
    private static final double SPEAR_ABORT_BELOW = 3;
    private static final int SPEAR_SETUP_MIN_TICKS = 25;
    private static final int SPEAR_SETUP_EXTRA_TICKS = 35;
    private static final int SPEAR_DIVE_TICKS = 70;
    private static final int SPEAR_BREAKAWAY_TICKS = 50;
    private static final float SPEAR_ALIGN_DEGREES = 35;
    private static final double SPEAR_YAW_TURN = 14;
    /** Spear climbs are stingier so wool lift does not park them a mile overhead. */
    private static final double SPEAR_PUFF_WHEN_BELOW = 6;

    private enum PatrolPath {
        CIRCLE,
        FIGURE_EIGHT,
        CLOVER,
        LONG_LOOP
    }

    private enum SpearPhase {
        SETUP,
        DIVE,
        BREAKAWAY
    }

    private final Mob mob;
    private final SkyGliderMob glider;
    private final float landChance;
    private final CombatStyle combatStyle;
    private final PatrolPath path;
    private final double pathScale;
    private final double pathSpeed;
    private final int circleSide;
    private double pathPhase;
    private int boostCharges = BOOST_CHARGES;
    private int burnTicks;
    private boolean redstoneBoosts;
    private int landingTicks;
    private boolean swooping;
    private int phaseTicks;
    private SpearPhase spearPhase = SpearPhase.SETUP;
    private @Nullable Vec3 patrolCenter;
    private boolean inbound;
    private @Nullable UUID fleetTarget;

    public <T extends Mob & SkyGliderMob> GliderMobFlight(T mob, float landChance) {
        this(mob, landChance, CombatStyle.SKY_CIRCLE);
    }

    public <T extends Mob & SkyGliderMob> GliderMobFlight(T mob, float landChance, CombatStyle combatStyle) {
        this.mob = mob;
        this.glider = mob;
        this.landChance = landChance;
        this.combatStyle = combatStyle;
        RandomSource random = mob.getRandom();
        this.circleSide = random.nextBoolean() ? 1 : -1;
        this.path = PatrolPath.values()[random.nextInt(PatrolPath.values().length)];
        this.pathScale = switch (this.path) {
            case CIRCLE -> 10 + random.nextDouble() * 8;
            case FIGURE_EIGHT -> 12 + random.nextDouble() * 10;
            case CLOVER -> 11 + random.nextDouble() * 9;
            case LONG_LOOP -> 14 + random.nextDouble() * 12;
        };
        this.pathSpeed = 0.035 + random.nextDouble() * 0.025;
        this.pathPhase = random.nextDouble() * Math.PI * 2;
        this.phaseTicks = SPEAR_SETUP_MIN_TICKS + random.nextInt(SPEAR_SETUP_EXTRA_TICKS);
    }

    public void setPatrolCenter(Vec3 center) {
        this.patrolCenter = center;
    }

    public @Nullable Vec3 patrolCenter() { return this.patrolCenter; }

    public void setRedstoneBoosts(boolean redstoneBoosts) {
        this.redstoneBoosts = redstoneBoosts;
    }

    public void beginInbound() {
        this.inbound = true;
    }

    public void setFleetTarget(ServerPlayer player) {
        this.fleetTarget = player.getUUID();
    }

    private @Nullable LivingEntity focus() {
        if (this.fleetTarget != null && this.mob.level() instanceof ServerLevel level) {
            Player player = level.getPlayerByUUID(this.fleetTarget);
            if (player != null && player.isAlive() && !player.isSpectator()) return player;
        }
        return this.mob.getTarget();
    }

    public boolean isInbound() {
        return this.inbound;
    }

    public void tick() {
        if (!(this.mob.level() instanceof ServerLevel level)) return;
        if (this.patrolCenter == null) this.patrolCenter = this.mob.position();
        if (this.landingTicks > 0) this.landingTicks--;
        if (this.phaseTicks > 0) this.phaseTicks--;
        if (this.mob.onGround()) this.boostCharges = BOOST_CHARGES;
        if (this.mob.isFallFlying()) this.mob.getNavigation().stop();

        // Portal sentries defend the portal itself. Combat steering used to pull them out of the room,
        // and a saved guard could drift farther away after its transient patrol center was lost.
        if (this.glider.isPortalGuard() && this.patrolCenter != null) {
            Vec3 center = this.patrolCenter;
            double horizontal = Math.hypot(this.mob.getX() - center.x, this.mob.getZ() - center.z);
            if (horizontal > 6 || Math.abs(this.mob.getY() - center.y) > 3) {
                this.mob.snapTo(center.x, center.y, center.z, this.mob.getYRot(), 0);
                this.mob.setDeltaMovement(Vec3.ZERO);
            }
            if (this.mob.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof GliderItem) {
                this.glider.setGliderFlying(true);
                maintainAltitude(level, center.y);
            }
            return;
        }

        if (!this.mob.isFallFlying()) {
            boolean falling = !this.mob.onGround() && this.mob.getDeltaMovement().y < 0 && this.mob.fallDistance > OPEN_FALL_DISTANCE;
            if (falling && this.landingTicks == 0 && this.mob.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof GliderItem) {
                this.glider.setGliderFlying(true);
            }
            return;
        }

        // Embers / redstone bottles are finite mid-fight, but recover slowly so they don't just sink forever.
        if (this.mob.tickCount % BOOST_REFILL_TICKS == 0 && this.boostCharges < BOOST_CHARGES) this.boostCharges++;

        if (this.inbound) {
            tickInbound(level);
            return;
        }

        LivingEntity target = focus();
        if (target == null) {
            this.swooping = false;
            this.spearPhase = SpearPhase.SETUP;
            maintainAltitude(level, this.patrolCenter.y);
            return;
        }

        // A fleet that reaches a sheltered player should settle on the nearby roof or platform.
        // Otherwise its usual orbit can keep it circling above an inaccessible room indefinitely.
        if (this.combatStyle != CombatStyle.HUNTER && this.glider.isFleetMember() && target.onGround() && !this.mob.getSensing().hasLineOfSight(target)
            && this.mob.distanceToSqr(target) < 12 * 12 && hasLandingSurface(level)) {
            this.glider.setGliderFlying(false);
            this.landingTicks = LANDING_TICKS;
            return;
        }

        // Airborne prey: drop the fancy pass and just chase at their height.
        if (this.combatStyle == CombatStyle.HUNTER) {
            this.swooping = false;
            if (target.isFallFlying() && target.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof GliderItem) {
                tickAirChase(level, target);
            } else {
                maintainAltitude(level, target.getY() + CIRCLE_HEIGHT + 5);
            }
            return;
        }
        if (isAirborne(target)) {
            this.swooping = false;
            this.spearPhase = SpearPhase.SETUP;
            tickAirChase(level, target);
            return;
        }

        if (this.combatStyle == CombatStyle.SPEAR_DIVE) {
            tickSpearDive(level, target);
            return;
        }

        Vec3 toTarget = target.position().subtract(this.mob.position());
        double sideways = toTarget.horizontalDistance();
        if (target.onGround() && sideways < LAND_RANGE && -toTarget.y > 0 && -toTarget.y < LAND_MAX_DROP
            && this.mob.getRandom().nextFloat() < this.landChance) {
            this.glider.setGliderFlying(false);
            this.landingTicks = LANDING_TICKS;
            return;
        }

        maintainAltitude(level, target.getY() + (this.swooping ? 1 : CIRCLE_HEIGHT));
        updateCirclePhase(sideways);
    }

    private static boolean isAirborne(LivingEntity target) {
        return !target.onGround() && !target.isInWater() && !target.isPassenger();
    }

    private boolean hasLandingSurface(ServerLevel level) {
        BlockPos below = this.mob.blockPosition().below();
        for (int depth = 0; depth < 12; depth++) {
            if (!level.getBlockState(below).isAir()) return true;
            below = below.below();
        }
        return false;
    }

    /**
     * Fleet approach: fly toward the nearest player (or current target) and settle down to combat height. Follow range
     * is only 48, so without this they would idle far outside aggro.
     */
    private void tickInbound(ServerLevel level) {
        LivingEntity focus = focus();
        if (focus == null) {
            var player = level.getNearestPlayer(this.mob, 256.0);
            if (player != null && !player.isSpectator()) focus = player;
        }
        if (focus == null) {
            maintainAltitude(level, this.patrolCenter != null ? this.patrolCenter.y : this.mob.getY());
            return;
        }

        double sideways = Math.hypot(focus.getX() - this.mob.getX(), focus.getZ() - this.mob.getZ());
        if (sideways <= INBOUND_HANDOFF) {
            this.inbound = false;
            this.patrolCenter = focus.position().add(0, INBOUND_AIM_ABOVE, 0);
            return;
        }
        holdChaseAltitude(level, focus.getY() + INBOUND_AIM_ABOVE);
    }

    /**
     * Fly straight at an airborne target and match their height. Never fold the glider here — that was dropping zombies
     * into the void when they "struck" mid-air.
     */
    private void tickAirChase(ServerLevel level, LivingEntity target) {
        holdChaseAltitude(level, target.getY() + CHASE_AIM_ABOVE);
    }

    /** Like {@link #holdAltitude}, but puffs sooner so chase keeps up with a climbing player. */
    private void holdChaseAltitude(ServerLevel level, double wantY) {
        if (this.burnTicks > 0) {
            if (this.mob.getY() >= wantY - 0.5) {
                this.burnTicks = 0;
                return;
            }
            if (this.redstoneBoosts) RedstoneBottleItem.burnTick(this.mob, this.burnTicks--);
            else EmberPuffItem.burnTick(this.mob, this.burnTicks--);
            return;
        }
        if (wantY - this.mob.getY() > CHASE_PUFF_WHEN_BELOW && this.boostCharges > 0) {
            this.boostCharges--;
            if (this.redstoneBoosts) {
                this.burnTicks = RedstoneBottleItem.BURN_TICKS;
                RedstoneBottleItem.playBoostSound(level, this.mob, this.mob.getSoundSource());
            } else {
                this.burnTicks = EmberPuffItem.BURN_TICKS;
                EmberPuffItem.playPuffSound(level, this.mob, this.mob.getSoundSource());
            }
        } else if (this.mob.getY() > wantY + 4) {
            softSinkToward(wantY);
        }
    }

    private void tickSpearDive(ServerLevel level, LivingEntity target) {
        Vec3 toTarget = target.position().subtract(this.mob.position());
        double sideways = toTarget.horizontalDistance();
        double aimY = target.getY() + SPEAR_AIM_ABOVE;
        // Hold high enough that a glide down the slope lands near aimY, not under the player.
        double approachY = aimY + sideways * SPEAR_SLOPE + SPEAR_SETUP_CLEARANCE;

        // Never set up on top of the player — peel out first so the dive comes from range.
        if (this.spearPhase == SpearPhase.SETUP && sideways < SPEAR_TOO_CLOSE) {
            this.spearPhase = SpearPhase.BREAKAWAY;
            this.phaseTicks = SPEAR_BREAKAWAY_TICKS;
        }

        switch (this.spearPhase) {
            case SETUP -> {
                holdAltitude(level, approachY);
                boolean inBand = sideways >= SPEAR_DIVE_START_MIN && sideways <= SPEAR_DIVE_START_MAX;
                boolean heightOk = this.mob.getY() >= aimY + 2 && this.mob.getY() <= approachY + 10;
                boolean linedUp = inBand && heightOk && facingTarget(toTarget);
                if (linedUp || (this.phaseTicks == 0 && inBand && heightOk)
                    || (this.phaseTicks == 0 && sideways > SPEAR_DIVE_START_MIN && heightOk)) {
                    this.spearPhase = SpearPhase.DIVE;
                    this.phaseTicks = SPEAR_DIVE_TICKS;
                    this.burnTicks = 0; // don't climb mid-dive
                }
            }
            case DIVE -> {
                // Track a glide slope into a point slightly above the player — no forced void sink.
                double slopeY = aimY + sideways * SPEAR_SLOPE;
                softMatchAltitude(level, slopeY);
                boolean nearStrike = sideways < SPEAR_STRIKE_RANGE
                    && this.mob.getY() >= target.getY() - 1
                    && this.mob.getY() <= target.getY() + 8;
                if (nearStrike) {
                    this.glider.setGliderFlying(false);
                    this.landingTicks = LANDING_TICKS + 20;
                    this.spearPhase = SpearPhase.BREAKAWAY;
                    this.phaseTicks = SPEAR_BREAKAWAY_TICKS;
                    return;
                }
                // Under the player or timed out — climb out wide for another pass.
                if (this.phaseTicks == 0
                    || this.mob.getY() < target.getY() - SPEAR_ABORT_BELOW
                    || (sideways < 3 && this.mob.getY() <= target.getY() + 1)) {
                    this.spearPhase = SpearPhase.BREAKAWAY;
                    this.phaseTicks = SPEAR_BREAKAWAY_TICKS;
                }
            }
            case BREAKAWAY -> {
                holdAltitude(level, aimY + SPEAR_SETUP_RADIUS * SPEAR_SLOPE + SPEAR_SETUP_CLEARANCE + 4);
                if (sideways >= SPEAR_SETUP_RADIUS || this.phaseTicks == 0) {
                    this.spearPhase = SpearPhase.SETUP;
                    this.phaseTicks = SPEAR_SETUP_MIN_TICKS + this.mob.getRandom().nextInt(SPEAR_SETUP_EXTRA_TICKS);
                }
            }
        }
    }

    /** Climb toward wantY, but cut the puff as soon as we are close so wool does not overshoot. */
    private void holdAltitude(ServerLevel level, double wantY) {
        if (this.burnTicks > 0) {
            if (this.mob.getY() >= wantY - 1) {
                this.burnTicks = 0;
                return;
            }
            if (this.redstoneBoosts) RedstoneBottleItem.burnTick(this.mob, this.burnTicks--);
            else EmberPuffItem.burnTick(this.mob, this.burnTicks--);
            return;
        }
        if (wantY - this.mob.getY() > SPEAR_PUFF_WHEN_BELOW && this.boostCharges > 0) {
            this.boostCharges--;
            if (this.redstoneBoosts) {
                this.burnTicks = RedstoneBottleItem.BURN_TICKS;
                RedstoneBottleItem.playBoostSound(level, this.mob, this.mob.getSoundSource());
            } else {
                this.burnTicks = EmberPuffItem.BURN_TICKS;
                EmberPuffItem.playPuffSound(level, this.mob, this.mob.getSoundSource());
            }
        } else if (this.mob.getY() > wantY + 6) {
            softSinkToward(wantY);
        }
    }

    /** Soft vertical match for the dive slope: puff if too low, ease down if too high. */
    private void softMatchAltitude(ServerLevel level, double wantY) {
        if (this.burnTicks > 0) {
            if (this.mob.getY() >= wantY) {
                this.burnTicks = 0;
            } else if (this.redstoneBoosts) {
                RedstoneBottleItem.burnTick(this.mob, this.burnTicks--);
            } else {
                EmberPuffItem.burnTick(this.mob, this.burnTicks--);
            }
            return;
        }
        if (wantY - this.mob.getY() > 5 && this.boostCharges > 0) {
            this.boostCharges--;
            this.burnTicks = 12;
            if (this.redstoneBoosts) RedstoneBottleItem.playBoostSound(level, this.mob, this.mob.getSoundSource());
            else EmberPuffItem.playPuffSound(level, this.mob, this.mob.getSoundSource());
            return;
        }
        if (this.mob.getY() > wantY + 1) softSinkToward(wantY);
    }

    private void softSinkToward(double wantY) {
        Vec3 motion = this.mob.getDeltaMovement();
        double excess = this.mob.getY() - wantY;
        double sink = Mth.clamp(excess * 0.035, 0.02, 0.12);
        this.mob.setDeltaMovement(motion.x, Math.min(motion.y, -sink), motion.z);
    }

    /** Drift follows facing, so turn just before glide moves. */
    public void steer() {
        if (!this.mob.isFallFlying() || this.mob.level().isClientSide()) return;
        float limit = (float) turnLimit();
        float yaw = desiredYaw();
        float turned = this.mob.getYRot() + Mth.clamp(Mth.wrapDegrees(yaw - this.mob.getYRot()), -limit, limit);
        this.mob.setYRot(turned);
        this.mob.setYBodyRot(turned);
        LivingEntity target = focus();
        // Skeletons circle with body yaw but keep their head on the prey so the crossbow aim reads cleanly.
        if (target != null && this.combatStyle == CombatStyle.SKY_CIRCLE && !isAirborne(target) && !this.swooping) {
            this.mob.setYHeadRot(yawToward(target.position().subtract(this.mob.position())));
        } else {
            this.mob.setYHeadRot(turned);
        }
    }

    private double turnLimit() {
        if (this.inbound) return INBOUND_YAW_TURN;
        LivingEntity target = focus();
        if (target != null && (this.combatStyle == CombatStyle.HUNTER ? target.isFallFlying() : isAirborne(target))) return CHASE_YAW_TURN;
        if (this.combatStyle == CombatStyle.SPEAR_DIVE && this.spearPhase != SpearPhase.SETUP) return SPEAR_YAW_TURN;
        return MAX_YAW_TURN;
    }

    private void maintainAltitude(ServerLevel level, double wantY) {
        if (this.burnTicks > 0) {
            // Cut early so a wool puff does not park them far above the side-circle band.
            if (this.mob.getY() >= wantY - 1) {
                this.burnTicks = 0;
                return;
            }
            if (this.redstoneBoosts) RedstoneBottleItem.burnTick(this.mob, this.burnTicks--);
            else EmberPuffItem.burnTick(this.mob, this.burnTicks--);
            return;
        }
        if (wantY - this.mob.getY() > PUFF_WHEN_BELOW && this.boostCharges > 0) {
            this.boostCharges--;
            if (this.redstoneBoosts) {
                this.burnTicks = RedstoneBottleItem.BURN_TICKS;
                RedstoneBottleItem.playBoostSound(level, this.mob, this.mob.getSoundSource());
            } else {
                this.burnTicks = EmberPuffItem.BURN_TICKS;
                EmberPuffItem.playPuffSound(level, this.mob, this.mob.getSoundSource());
            }
        } else if (this.mob.getY() > wantY + 3) {
            softSinkToward(wantY);
        }
    }

    private void updateCirclePhase(double sideways) {
        if (this.swooping) {
            if (this.phaseTicks == 0 || sideways < 3) {
                this.swooping = false;
                this.phaseTicks = CIRCLE_BEFORE_SWOOP;
            }
            return;
        }
        if (this.phaseTicks == 0 && sideways < CIRCLE_RADIUS * 1.6) {
            this.swooping = true;
            this.phaseTicks = SWOOP_MIN_TICKS + this.mob.getRandom().nextInt(SWOOP_MAX_TICKS - SWOOP_MIN_TICKS + 1);
        }
    }

    private float desiredYaw() {
        if (this.glider.isPortalGuard() && this.patrolCenter != null) {
            return circleYaw(this.patrolCenter, 3);
        }
        if (this.inbound) {
            LivingEntity focus = focus();
            if (focus == null && this.mob.level() instanceof ServerLevel level) {
                var player = level.getNearestPlayer(this.mob, 256.0);
                if (player != null && !player.isSpectator()) focus = player;
            }
            if (focus != null) return yawToward(focus.position().subtract(this.mob.position()));
            return this.mob.getYRot();
        }

        LivingEntity target = focus();
        if (target == null) return patrolYaw();

        if (this.combatStyle == CombatStyle.HUNTER) {
            return target.isFallFlying() ? yawToward(target.position().subtract(this.mob.position()))
                : circleYaw(target.position(), HUNTER_RADIUS);
        }
        if (isAirborne(target)) {
            return yawToward(target.position().subtract(this.mob.position()));
        }

        if (this.combatStyle == CombatStyle.SPEAR_DIVE) {
            Vec3 toTarget = target.position().subtract(this.mob.position());
            return switch (this.spearPhase) {
                case SETUP -> circleYaw(target.position(), SPEAR_SETUP_RADIUS);
                case DIVE -> yawToward(toTarget);
                case BREAKAWAY -> {
                    Vec3 away = new Vec3(this.mob.getX() - target.getX(), 0, this.mob.getZ() - target.getZ());
                    if (away.lengthSqr() < 1.0E-4) {
                        float angle = this.mob.getYRot() * Mth.DEG_TO_RAD;
                        yield yawToward(new Vec3(-Math.sin(angle), 0, Math.cos(angle)));
                    }
                    // Mostly straight out, light tangent so they don't corkscrew back in.
                    Vec3 radial = away.normalize();
                    Vec3 tangent = new Vec3(-radial.z * this.circleSide, 0, radial.x * this.circleSide);
                    yield yawToward(radial.scale(1.2).add(tangent.scale(0.25)));
                }
            };
        }

        if (this.swooping) {
            Vec3 to = target.position().subtract(this.mob.position());
            return yawToward(to);
        }
        return circleYaw(target.position(), CIRCLE_RADIUS);
    }

    private boolean facingTarget(Vec3 toTarget) {
        if (toTarget.horizontalDistanceSqr() < 1.0E-4) return false;
        float want = yawToward(toTarget);
        return Math.abs(Mth.wrapDegrees(want - this.mob.getYRot())) <= SPEAR_ALIGN_DEGREES;
    }

    private float patrolYaw() {
        if (this.glider.isPortalGuard() && this.patrolCenter != null) {
            return circleYaw(this.patrolCenter, 3);
        }
        this.pathPhase += this.pathSpeed * this.circleSide;
        Vec3 waypoint = pathPoint(this.pathPhase + PATH_LOOK_AHEAD * this.circleSide);
        return yawToward(waypoint.subtract(this.mob.position()));
    }

    private Vec3 pathPoint(double t) {
        Vec3 center = this.patrolCenter != null ? this.patrolCenter : this.mob.position();
        double s = this.pathScale;
        return switch (this.path) {
            case CIRCLE -> center.add(Math.cos(t) * s, 0, Math.sin(t) * s);
            case FIGURE_EIGHT -> {
                double x = s * Math.sin(t);
                double z = s * Math.sin(t) * Math.cos(t);
                yield center.add(x, 0, z);
            }
            case CLOVER -> {
                double r = s * Math.cos(2 * t);
                yield center.add(r * Math.cos(t), 0, r * Math.sin(t));
            }
            case LONG_LOOP -> center.add(s * 2.2 * Math.cos(t), 0, s * 0.5 * Math.sin(t));
        };
    }

    private float circleYaw(Vec3 center, double radius) {
        Vec3 away = new Vec3(this.mob.getX() - center.x, 0, this.mob.getZ() - center.z);
        double dist = away.length();
        if (dist < 0.001) return this.mob.getYRot();
        Vec3 radial = away.scale(1.0 / dist);
        Vec3 tangent = new Vec3(-radial.z * this.circleSide, 0, radial.x * this.circleSide);
        double error = dist - radius;
        Vec3 dir = tangent.subtract(radial.scale(Mth.clamp(error * 0.08, -0.6, 0.6)));
        return yawToward(dir);
    }

    private float yawToward(Vec3 dir) {
        if (dir.horizontalDistanceSqr() < 1.0E-6) return this.mob.getYRot();
        return (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90;
    }
}
