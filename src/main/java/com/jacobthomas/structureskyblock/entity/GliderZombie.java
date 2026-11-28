package com.jacobthomas.structureskyblock.entity;

import net.minecraft.server.level.ServerPlayer;
import com.jacobthomas.structureskyblock.item.GliderItem;
import com.jacobthomas.structureskyblock.item.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A gliding zombie with a Knockback wooden spear. Idle, it patrols a spawn area; in a fight it flanks wide, then
 * commits a long dive to spear you instead of hanging overhead.
 */
public class GliderZombie extends Zombie implements SkyGliderMob {
    private final GliderMobFlight flight = new GliderMobFlight(this, 0.04F, GliderMobFlight.CombatStyle.SPEAR_DIVE);
    private int raidLevel = 2;
    private boolean fleetMember;
    private boolean portalGuard;
    private boolean totemGranted;

    public GliderZombie(EntityType<? extends GliderZombie> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes().add(Attributes.FOLLOW_RANGE, 48.0);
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
        ItemStack weapon = new ItemStack(switch (this.raidLevel) {
            case 1 -> Items.STONE_SWORD;
            case 3 -> Items.NETHERITE_AXE;
            default -> Items.IRON_SPEAR;
        });
        if (this.raidLevel == 2) {
            var enchantments = this.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
            weapon.enchant(enchantments.getOrThrow(Enchantments.KNOCKBACK), 2);
        }
        this.setItemSlot(EquipmentSlot.MAINHAND, weapon);
        if (this.raidLevel == 3) {
            this.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
            this.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            this.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
            if (!this.totemGranted) {
                this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(ModItems.VOID_TOTEM.get()));
                this.totemGranted = true;
            }
            this.setDropChance(EquipmentSlot.OFFHAND, 0);
        }
    }

    @Override
    public int raidLevel() {
        return this.raidLevel;
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_SPEAR));
        this.flight.setRedstoneBoosts(GliderMobGear.equip(this, random));
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason spawnReason,
        @Nullable SpawnGroupData groupData) {
        groupData = super.finalizeSpawn(level, difficulty, spawnReason, groupData);
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_SPEAR));
        if (!(this.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof GliderItem)) {
            this.flight.setRedstoneBoosts(GliderMobGear.equip(this, this.getRandom()));
        }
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
        if ((this.raidLevel == 1 && !this.getMainHandItem().is(Items.STONE_SWORD))
            || (this.raidLevel == 2 && !this.getMainHandItem().is(Items.IRON_SPEAR))
            || (this.raidLevel == 3 && !this.getMainHandItem().is(Items.NETHERITE_AXE))) {
            this.setRaidLevel(this.raidLevel);
        }
        if (this.raidLevel == 3 && !this.totemGranted) {
            this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(ModItems.VOID_TOTEM.get()));
            this.setDropChance(EquipmentSlot.OFFHAND, 0);
            this.totemGranted = true;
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
