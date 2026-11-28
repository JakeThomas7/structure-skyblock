package com.jacobthomas.structureskyblock.entity;

import net.minecraft.core.registries.Registries;
import com.jacobthomas.structureskyblock.item.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A gliding skeleton with a Multishot crossbow. Idle, it orbits its spawn area; once it spots prey it circles and
 * swoops to shoot, rarely landing.
 */
public class GliderSkeleton extends Skeleton implements CrossbowAttackMob, SkyGliderMob {
    private static final EntityDataAccessor<Boolean> CHARGING = SynchedEntityData.defineId(GliderSkeleton.class, EntityDataSerializers.BOOLEAN);
    private static final float LAND_CHANCE = 0.06F;

    private final GliderMobFlight flight = new GliderMobFlight(this, LAND_CHANCE);
    private boolean fleetMember;
    private boolean portalGuard;
    private boolean totemGranted;
    private int raidLevel = 2;

    public GliderSkeleton(EntityType<? extends GliderSkeleton> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return AbstractSkeleton.createAttributes().add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    public void setPatrolCenter(Vec3 center) {
        this.flight.setPatrolCenter(center);
    }

    @Override
    public void setGliderFlying(boolean flying) {
        this.setSharedFlag(FLAG_FALL_FLYING, flying);
    }

    @Override
    public void setFleetMember(boolean fleet) {
        this.fleetMember = fleet;
    }

    @Override
    public boolean isFleetMember() {
        return this.fleetMember;
    }

    @Override
    public void setPortalGuard(boolean guard) {
        this.portalGuard = guard;
        if (guard) this.setPersistenceRequired();
    }

    @Override
    public boolean isPortalGuard() {
        return this.portalGuard;
    }

    @Override
    public void beginInbound() {
        this.flight.beginInbound();
    }

    @Override
    public void setFleetTarget(ServerPlayer player) {
        this.flight.setFleetTarget(player);
    }

    @Override
    public void setRaidLevel(int level) {
        this.raidLevel = Math.clamp(level, 1, 3);
        ItemStack weapon = new ItemStack(this.raidLevel == 2 ? Items.CROSSBOW : Items.BOW);
        var enchantments = this.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        if (this.raidLevel == 1) {
            weapon.enchant(enchantments.getOrThrow(Enchantments.PUNCH), 1);
        } else if (this.raidLevel == 2) {
            weapon.enchant(enchantments.getOrThrow(Enchantments.MULTISHOT), 1);
            weapon.enchant(enchantments.getOrThrow(Enchantments.PUNCH), 2);
        }
        this.setItemSlot(EquipmentSlot.MAINHAND, weapon);
        if (this.raidLevel == 3) {
            this.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
            this.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            this.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
            if (!this.totemGranted) {
                this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(ModItems.VOID_TOTEM.get()));
                this.totemGranted = true;
            }
            this.setDropChance(EquipmentSlot.OFFHAND, 0);
        }
        this.reassessWeaponGoal();
    }

    @Override
    public int raidLevel() {
        return this.raidLevel;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        super.defineSynchedData(entityData);
        entityData.define(CHARGING, false);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.reassessWeaponGoal();
    }

    @Override
    public void reassessWeaponGoal() {
        if (this.level() == null || this.level().isClientSide()) return;
        this.goalSelector.removeAllGoals(goal -> goal instanceof RangedBowAttackGoal || goal instanceof MeleeAttackGoal
            || goal instanceof RangedCrossbowAttackGoal || goal instanceof GliderCrossbowAttackGoal
            || goal instanceof GliderBowAttackGoal);
        if (this.getMainHandItem().is(Items.BOW)) {
            this.goalSelector.addGoal(4, this.raidLevel == 3
                ? new GliderBowAttackGoal(this, 6, 3, 40)
                : new GliderBowAttackGoal(this, 40));
        } else {
            // Vanilla crossbow AI waits on ground pathfinding that glider flight keeps cancelled.
            this.goalSelector.addGoal(4, new GliderCrossbowAttackGoal<>(this, 32.0F));
        }
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
        this.flight.setRedstoneBoosts(GliderMobGear.equip(this, random));
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason spawnReason,
        @Nullable SpawnGroupData groupData) {
        groupData = super.finalizeSpawn(level, difficulty, spawnReason, groupData);
        this.setRaidLevel(2);
        this.flight.setPatrolCenter(this.position());
        return groupData;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        this.flight.tick();
    }

    @Override
    public void travel(Vec3 input) {
        this.flight.steer();
        super.travel(input);
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        if (this.getMainHandItem().is(Items.BOW)) super.performRangedAttack(target, power);
        else this.performCrossbowAttack(this, 1.6F);
    }

    @Override
    public void setChargingCrossbow(boolean charging) {
        this.entityData.set(CHARGING, charging);
    }

    @Override
    public void onCrossbowAttackPerformed() {
        this.noActionTime = 0;
    }

    public boolean isChargingCrossbow() {
        return this.entityData.get(CHARGING);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("FleetMember", this.fleetMember);
        output.putBoolean("PortalGuard", this.portalGuard);
        if (this.portalGuard && this.flight.patrolCenter() != null) {
            Vec3 center = this.flight.patrolCenter();
            output.putDouble("PortalPatrolX", center.x);
            output.putDouble("PortalPatrolY", center.y);
            output.putDouble("PortalPatrolZ", center.z);
        }
        output.putInt("RaidLevel", this.raidLevel);
        output.putBoolean("TotemGranted", this.totemGranted);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.fleetMember = input.getBooleanOr("FleetMember", false);
        this.portalGuard = input.getBooleanOr("PortalGuard", false);
        if (this.portalGuard) {
            double x = input.getDoubleOr("PortalPatrolX", Double.NaN);
            double y = input.getDoubleOr("PortalPatrolY", Double.NaN);
            double z = input.getDoubleOr("PortalPatrolZ", Double.NaN);
            if (Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)) this.flight.setPatrolCenter(new Vec3(x, y, z));
        }
        this.raidLevel = input.getIntOr("RaidLevel", 2);
        this.totemGranted = input.getBooleanOr("TotemGranted", false);
        if ((this.raidLevel == 2 && !this.getMainHandItem().is(Items.CROSSBOW))
            || (this.raidLevel != 2 && !this.getMainHandItem().is(Items.BOW))) {
            this.setRaidLevel(this.raidLevel);
        } else {
            this.reassessWeaponGoal();
        }
        if (this.raidLevel == 3 && !this.totemGranted) {
            this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(ModItems.VOID_TOTEM.get()));
            this.setDropChance(EquipmentSlot.OFFHAND, 0);
            this.totemGranted = true;
        }
        if (this.raidLevel == 3 && this.getItemBySlot(EquipmentSlot.HEAD).is(Items.LEATHER_HELMET)) {
            this.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
            this.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            this.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        }
        if (this.portalGuard) this.setPersistenceRequired();
    }

    @Override
    public void checkDespawn() {
        GliderMobSpawner.checkDespawn(this);
    }

    @Override
    public boolean removeWhenFarAway(double distanceSqr) {
        return !this.portalGuard;
    }
}
