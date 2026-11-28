package com.jacobthomas.structureskyblock.entity;

import com.jacobthomas.structureskyblock.item.GliderItem;
import com.jacobthomas.structureskyblock.item.ModItems;
import java.util.UUID;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A fleet scout that watches from a wide orbit and fires breaker bolts only at deployed gliders. */
public class GliderHunter extends WitherSkeleton implements CrossbowAttackMob, SkyGliderMob {
    private static final EntityDataAccessor<Boolean> CHARGING = SynchedEntityData.defineId(GliderHunter.class, EntityDataSerializers.BOOLEAN);
    private final GliderMobFlight flight = new GliderMobFlight(this, 0, GliderMobFlight.CombatStyle.HUNTER);
    private boolean fleetMember;
    private @Nullable UUID assignedPlayer;

    public GliderHunter(EntityType<? extends GliderHunter> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return WitherSkeleton.createAttributes().add(Attributes.FOLLOW_RANGE, 160.0);
    }

    @Override public void setPatrolCenter(Vec3 center) { this.flight.setPatrolCenter(center); }
    @Override public void setGliderFlying(boolean flying) { this.setSharedFlag(FLAG_FALL_FLYING, flying); }
    @Override public void setFleetMember(boolean fleet) { this.fleetMember = fleet; }
    @Override public boolean isFleetMember() { return this.fleetMember; }
    @Override public void setPortalGuard(boolean guard) {}
    @Override public boolean isPortalGuard() { return false; }
    @Override public void beginInbound() { this.flight.beginInbound(); }
    @Override public void setFleetTarget(ServerPlayer player) {
        this.assignedPlayer = player.getUUID();
        this.flight.setFleetTarget(player);
    }
    @Override public void setRaidLevel(int level) {}
    @Override public int raidLevel() { return 2; }

    private static boolean hasDeployedGlider(LivingEntity target) {
        return target instanceof ServerPlayer && target.isFallFlying()
            && target.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof GliderItem;
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        boolean assigned = this.assignedPlayer == null || target instanceof ServerPlayer player
            && this.assignedPlayer.equals(player.getUUID());
        super.setTarget(target != null && assigned && hasDeployedGlider(target) ? target : null);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(CHARGING, false);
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
            || goal instanceof RangedCrossbowAttackGoal || goal instanceof GliderCrossbowAttackGoal);
        this.goalSelector.addGoal(4, new GliderCrossbowAttackGoal<>(this, 38.0F));
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
        this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(ModItems.GLIDER_BREAKER_BOLT.get()));
        this.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.STRAW_GLIDER.get()));
        this.setDropChance(EquipmentSlot.MAINHAND, 0);
        this.setDropChance(EquipmentSlot.OFFHAND, 0);
        this.setDropChance(EquipmentSlot.CHEST, 0);
        this.flight.setRedstoneBoosts(true);
    }

    @Override
    public ItemStack getProjectile(ItemStack weapon) {
        return weapon.is(Items.CROSSBOW) ? new ItemStack(ModItems.GLIDER_BREAKER_BOLT.get()) : super.getProjectile(weapon);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
        EntitySpawnReason reason, @Nullable SpawnGroupData groupData) {
        groupData = super.finalizeSpawn(level, difficulty, reason, groupData);
        this.flight.setPatrolCenter(this.position());
        this.reassessWeaponGoal();
        return groupData;
    }

    @Override
    public void aiStep() {
        if (!this.level().isClientSide()) {
            this.discard();
            return;
        }
        if (!this.level().isClientSide() && this.assignedPlayer != null && this.level() instanceof ServerLevel level) {
            if (level.getPlayerByUUID(this.assignedPlayer) instanceof ServerPlayer player) {
                this.flight.setFleetTarget(player);
                this.setTarget(hasDeployedGlider(player) ? player : null);
            } else {
                this.setTarget(null);
            }
        }
        super.aiStep();
        this.flight.tick();
    }

    @Override public void travel(Vec3 input) { this.flight.steer(); super.travel(input); }
    @Override public void performRangedAttack(LivingEntity target, float power) {
        if (hasDeployedGlider(target)) this.performCrossbowAttack(this, 1.6F);
    }
    @Override public void setChargingCrossbow(boolean charging) { this.entityData.set(CHARGING, charging); }
    @Override public void onCrossbowAttackPerformed() { this.noActionTime = 0; }
    public boolean isChargingCrossbow() { return this.entityData.get(CHARGING); }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("FleetMember", this.fleetMember);
        if (this.assignedPlayer != null) output.putString("AssignedPlayer", this.assignedPlayer.toString());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.fleetMember = input.getBooleanOr("FleetMember", false);
        input.getString("AssignedPlayer").ifPresent(value -> {
            try { this.assignedPlayer = UUID.fromString(value); }
            catch (IllegalArgumentException ignored) { this.assignedPlayer = null; }
        });
        this.flight.setRedstoneBoosts(true);
        this.reassessWeaponGoal();
    }

    @Override public void checkDespawn() { GliderMobSpawner.checkDespawn(this); }
}
