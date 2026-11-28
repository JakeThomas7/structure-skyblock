package com.jacobthomas.structureskyblock.entity;

import com.jacobthomas.structureskyblock.item.GliderItem;
import com.jacobthomas.structureskyblock.item.ModItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/** Level-dependent drops shared by all three glider raiders. */
public final class GliderMobLoot {
    private GliderMobLoot() {}

    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || mob instanceof GliderHunter || !(mob instanceof SkyGliderMob glider)
            || !(mob.level() instanceof ServerLevel level) || !level.getGameRules().get(GameRules.MOB_DROPS)) return;
        ItemStack equippedGlider = mob.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
        if (!(equippedGlider.getItem() instanceof GliderItem)) {
            equippedGlider = event.getDrops().stream().map(ItemEntity::getItem)
                .filter(stack -> stack.getItem() instanceof GliderItem).findFirst().orElse(ItemStack.EMPTY);
        }
        // Saved mobs from older versions may still have an independent equipment drop chance.
        event.getDrops().removeIf(drop -> drop.getItem().getItem() instanceof GliderItem);
        int tier = glider.raidLevel();
        if (tier >= 2) add(event, mob, new ItemStack(Items.LEATHER));
        if (tier == 3) {
            add(event, mob, new ItemStack(Items.IRON_INGOT, 2 + mob.getRandom().nextInt(2)));
            add(event, mob, new ItemStack(Items.DIAMOND));
            if (mob.getRandom().nextFloat() < 0.20F) add(event, mob, new ItemStack(ModItems.VOID_TOTEM.get()));
        } else if (equippedGlider.getItem() instanceof GliderItem) {
            boolean redstone = equippedGlider.is(ModItems.STRAW_GLIDER.get());
            var fuel = redstone ? ModItems.REDSTONE_BOTTLE.get() : ModItems.EMBER_PUFF.get();
            float roll = mob.getRandom().nextFloat();
            if (tier == 1 && roll < 0.40F) {
                add(event, mob, new ItemStack(fuel));
            } else if (tier == 2) {
                if (roll < 0.20F) add(event, mob, new ItemStack(fuel));
                else if (roll < 0.40F) add(event, mob, new ItemStack(fuel, 2));
                else if (roll < 0.55F) add(event, mob, equippedGlider.copy());
            }
        }
    }

    private static void add(LivingDropsEvent event, Mob mob, ItemStack stack) {
        event.getDrops().add(new ItemEntity(mob.level(), mob.getX(), mob.getY(), mob.getZ(), stack));
    }
}
