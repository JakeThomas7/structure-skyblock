package com.jacobthomas.structureskyblock.entity;

import com.jacobthomas.structureskyblock.item.GliderItem;
import com.jacobthomas.structureskyblock.mixin.CreeperPowerAccessor;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.SwellGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** A gliding fleet bomber; spawn eggs create an ordinary ground creeper with the chosen power tier. */
public class GliderCreeper extends Creeper implements SkyGliderMob {
    private final GliderCreeperFlight flight = new GliderCreeperFlight(this);
    private boolean fleetMember;
    private int raidLevel = 1;

    public GliderCreeper(EntityType<? extends GliderCreeper> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Creeper.createAttributes().add(Attributes.FOLLOW_RANGE, 64.0);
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
    public void beginInbound() {
        this.flight.beginInbound();
    }

    @Override
    public void setFleetTarget(ServerPlayer player) {
        this.flight.setFleetTarget(player);
    }

    @Override
    public void setRaidLevel(int level) {
        this.raidLevel = Math.clamp(level, 1, 2);
        this.flight.setBombCount(this.raidLevel == 2 ? 4 : 2);
        this.entityData.set(CreeperPowerAccessor.structureskyblock$powerData(), this.raidLevel == 2);
    }

    @Override
    public int raidLevel() {
        return this.raidLevel;
    }

    @Override
    protected void registerGoals() {
        // Flight owns the bombing run; after landing, use ordinary creeper pursuit and swelling.
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new SwellGoal(this) {
            @Override
            public boolean canUse() { return flight.isGrounded() && super.canUse(); }
        });
        this.goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Ocelot.class, 6.0F, 1.0, 1.2));
        this.goalSelector.addGoal(3, new AvoidEntityGoal<>(this, Cat.class, 6.0F, 1.0, 1.2));
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.0, false) {
            @Override
            public boolean canUse() { return flight.isGrounded() && super.canUse(); }
        });
        this.goalSelector.addGoal(5, new RandomStrollGoal(this, 0.8) {
            @Override
            public boolean canUse() { return flight.isGrounded() && super.canUse(); }
        });
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
        this.targetSelector.addGoal(2, new HurtByTargetGoal(this));
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        this.flight.setRedstoneBoosts(GliderMobGear.equip(this, random));
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason spawnReason,
        @Nullable SpawnGroupData groupData) {
        groupData = super.finalizeSpawn(level, difficulty, spawnReason, groupData);
        if (!(this.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).getItem() instanceof GliderItem)) {
            this.flight.setRedstoneBoosts(GliderMobGear.equip(this, this.getRandom()));
        }
        this.flight.setPatrolCenter(this.position());
        if (spawnReason == EntitySpawnReason.SPAWN_ITEM_USE || spawnReason == EntitySpawnReason.COMMAND) {
            this.flight.startGrounded();
        } else {
            this.setGliderFlying(true);
        }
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
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("FleetMember", this.fleetMember);
        output.putInt("RaidLevel", this.raidLevel);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.fleetMember = input.getBooleanOr("FleetMember", false);
        this.raidLevel = input.getIntOr("RaidLevel", 1);
        this.flight.setBombCount(this.raidLevel == 2 ? 4 : 2);
        if (this.raidLevel == 2 && !this.isPowered()) this.setRaidLevel(2);
    }

    @Override
    public void checkDespawn() {
        GliderMobSpawner.checkDespawn(this);
    }

    @Override
    public boolean removeWhenFarAway(double distanceSqr) {
        return true;
    }
}
