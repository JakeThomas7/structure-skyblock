package com.jacobthomas.structureskyblock.item;

import com.jacobthomas.structureskyblock.entity.GliderBreakerBolt;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Arrow ammo for bows and crossbows, both of which accept the minecraft:arrows item tag. */
public final class GliderBreakerBoltItem extends ArrowItem {
    public GliderBreakerBoltItem(Properties properties) {
        super(properties);
    }

    @Override
    public AbstractArrow createArrow(Level level, ItemStack ammo, LivingEntity shooter, ItemStack weapon) {
        return new GliderBreakerBolt(level, shooter, ammo, weapon);
    }

    @Override
    public Projectile asProjectile(Level level, Position position, ItemStack ammo, Direction direction) {
        return new GliderBreakerBolt(level, position.x(), position.y(), position.z(), ammo);
    }
}
