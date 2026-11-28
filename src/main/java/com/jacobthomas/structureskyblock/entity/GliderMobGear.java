package com.jacobthomas.structureskyblock.entity;

import com.jacobthomas.structureskyblock.item.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.neoforged.neoforge.registries.DeferredItem;

/** Straw, leather, or wool glider plus a leather helm dyed to match. */
public final class GliderMobGear {
    /** The mutually exclusive fuel/glider loot roll handles chest drops. */
    private static final float GLIDER_DROP_CHANCE = 0.0F;
    private static final float LEATHER_CHANCE = 0.45F;
    private static final float WOOL_CHANCE = 0.30F;
    /** Remainder is wheat/straw with redstone bottles. */

    private enum Loadout {
        STRAW(ModItems.STRAW_GLIDER, 0xE6C35C, false, true),
        LEATHER(ModItems.LEATHER_GLIDER, 0xA06540, false, false),
        WOOL(ModItems.WOOL_GLIDER, 0xF5F5F5, true, false);

        private final DeferredItem<? extends Item> glider;
        private final int helmRgb;
        private final boolean unbreakable;
        private final boolean redstoneBoosts;

        Loadout(DeferredItem<? extends Item> glider, int helmRgb, boolean unbreakable, boolean redstoneBoosts) {
            this.glider = glider;
            this.helmRgb = helmRgb;
            this.unbreakable = unbreakable;
            this.redstoneBoosts = redstoneBoosts;
        }
    }

    private GliderMobGear() {}

    /**
     * Equips glider and matching helm. Returns {@code true} when this mob burns redstone bottles for altitude
     * (wheat/straw loadout).
     */
    public static boolean equip(Mob mob, RandomSource random) {
        float roll = random.nextFloat();
        Loadout loadout = roll < LEATHER_CHANCE ? Loadout.LEATHER
            : roll < LEATHER_CHANCE + WOOL_CHANCE ? Loadout.WOOL
            : Loadout.STRAW;
        ItemStack glider = new ItemStack(loadout.glider.get());
        if (loadout.unbreakable) glider.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        mob.setItemSlot(EquipmentSlot.CHEST, glider);
        mob.setDropChance(EquipmentSlot.CHEST, GLIDER_DROP_CHANCE);

        ItemStack helm = new ItemStack(Items.LEATHER_HELMET);
        helm.set(DataComponents.DYED_COLOR, new DyedItemColor(loadout.helmRgb));
        mob.setItemSlot(EquipmentSlot.HEAD, helm);
        return loadout.redstoneBoosts;
    }
}
