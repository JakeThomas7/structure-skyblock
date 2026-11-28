package com.jacobthomas.structureskyblock.item;

import com.jacobthomas.structureskyblock.entity.SkyGliderMob;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Carried anywhere in the inventory, it pops on the first hit of void damage and fires the player straight up. Slow
 * falling starts at the top of the arc so the way back down is survivable.
 */
public final class VoidTotemItem extends Item {
    /** Blocks per tick. Against air drag and gravity this climbs about 330 blocks: from void damage to above the sky. */
    private static final double LAUNCH_SPEED = 12.0;
    private static final int SLOW_FALL_TICKS = 20 * 20;
    private static final byte TOTEM_POP_EVENT = 35;

    private static final Set<UUID> RISING = new HashSet<>();
    private static final Set<UUID> MOB_RISING = new HashSet<>();

    public VoidTotemItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("item.structureskyblock.void_totem.tooltip"));
    }

    public static ItemStack find(Player player) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.getItem() instanceof VoidTotemItem) return stack;
        }
        return ItemStack.EMPTY;
    }

    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD)) return;
        if ((event.getEntity() instanceof Mob && MOB_RISING.contains(event.getEntity().getUUID()))
            || (event.getEntity() instanceof ServerPlayer && RISING.contains(event.getEntity().getUUID()))) {
            event.setCanceled(true);
            return;
        }
        if (event.getEntity() instanceof Mob mob && mob instanceof SkyGliderMob glider && glider.raidLevel() == 3) {
            ItemStack totem = mob.getItemBySlot(EquipmentSlot.OFFHAND);
            if (!totem.is(ModItems.VOID_TOTEM.get())) return;
            event.setCanceled(true);
            mob.level().broadcastEntityEvent(mob, TOTEM_POP_EVENT);
            mob.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            glider.setGliderFlying(false);
            mob.resetFallDistance();
            mob.setDeltaMovement(0, LAUNCH_SPEED, 0);
            mob.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SLOW_FALL_TICKS));
            MOB_RISING.add(mob.getUUID());
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack totem = find(player);
        if (totem.isEmpty()) return;

        event.setCanceled(true);
        // The client shows the pop before the inventory update arrives, so it can still find the totem to display.
        player.level().broadcastEntityEvent(player, TOTEM_POP_EVENT);
        totem.shrink(1);
        player.stopFallFlying();
        player.resetFallDistance();
        player.setDeltaMovement(0, LAUNCH_SPEED, 0);
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        RISING.add(player.getUUID());
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !RISING.contains(player.getUUID())) return;
        if (!player.isAlive()) {
            RISING.remove(player.getUUID());
            return;
        }
        player.resetFallDistance();
        if (player.getDeltaMovement().y > 0) return;
        RISING.remove(player.getUUID());
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SLOW_FALL_TICKS));
    }

    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob instanceof SkyGliderMob glider)
            || !MOB_RISING.contains(mob.getUUID())) return;
        if (!mob.isAlive()) {
            MOB_RISING.remove(mob.getUUID());
            return;
        }
        mob.resetFallDistance();
        if (mob.getDeltaMovement().y > 0) return;
        MOB_RISING.remove(mob.getUUID());
        glider.setGliderFlying(true);
        mob.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SLOW_FALL_TICKS));
    }
}
