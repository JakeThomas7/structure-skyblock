package com.jacobthomas.structureskyblock.item;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * A speed burst with a lighter climb than an Ember Puff. Only the redstone is used up; the empty bottle comes back.
 */
public final class RedstoneBottleItem extends Item {
    public static final int BURN_TICKS = 40;
    /** About half an Ember Puff's climb. */
    private static final double GLIDER_LIFT = 0.015;
    private static final double GLIDER_MAX_CLIMB = 0.15;
    /** Extra forward speed on drifting gliders (yaw-facing). */
    private static final double DRIFT_SPEED_PUSH = 0.045;
    private static final double WING_PUSH = 0.04;
    private static final double WING_LIFT = 0.003;
    private static final double MAX_SPEED = 1.45;

    private static final Map<UUID, Integer> CLIENT_BURNS = new HashMap<>();
    private static final Map<UUID, Integer> SERVER_BURNS = new HashMap<>();

    public RedstoneBottleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isFallFlying()) return InteractionResult.PASS;

        burns(level).put(player.getUUID(), BURN_TICKS);
        if (level instanceof ServerLevel serverLevel) {
            playBoostSound(serverLevel, player, SoundSource.PLAYERS);
        }
        ItemStack bottle = ItemUtils.createFilledResult(player.getItemInHand(hand), player, new ItemStack(Items.GLASS_BOTTLE));
        return InteractionResult.SUCCESS.heldItemTransformedTo(bottle);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("item.structureskyblock.redstone_bottle.tooltip"));
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        Map<UUID, Integer> burns = burns(player.level());
        Integer left = burns.get(player.getUUID());
        if (left == null) return;
        if (left <= 0 || !player.isFallFlying()) {
            burns.remove(player.getUUID());
            return;
        }
        burns.put(player.getUUID(), left - 1);
        burnTick(player, left);
    }

    /** One tick of a burning bottle on any flyer; {@code left} is the ticks of burn remaining. */
    public static void burnTick(LivingEntity flyer, int left) {
        Vec3 look = flyer.getLookAngle();
        Vec3 motion = flyer.getDeltaMovement();
        double lift = GliderItem.driftLift(flyer);
        if (lift > 0) {
            float yaw = flyer.getYRot() * Mth.DEG_TO_RAD;
            Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
            Vec3 next = motion.add(forward.scale(DRIFT_SPEED_PUSH));
            if (next.y < GLIDER_MAX_CLIMB * lift) next = next.add(0, GLIDER_LIFT * lift, 0);
            flyer.setDeltaMovement(next);
        } else if (motion.length() < MAX_SPEED) {
            flyer.setDeltaMovement(motion.add(look.scale(WING_PUSH)).add(0, WING_LIFT, 0));
        }

        if (flyer.level() instanceof ServerLevel level && left % 2 == 0) {
            Vec3 behind = flyer.position().subtract(look.scale(0.6));
            level.sendParticles(DustParticleOptions.REDSTONE, behind.x, behind.y + 0.4, behind.z, 3, 0.15, 0.15, 0.15, 0);
        }
    }

    public static void playBoostSound(ServerLevel level, LivingEntity flyer, SoundSource source) {
        level.playSound(null, flyer.getX(), flyer.getY(), flyer.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH,
            source, 0.55F, 1.35F + level.getRandom().nextFloat() * 0.15F);
    }

    private static Map<UUID, Integer> burns(Level level) {
        return level.isClientSide() ? CLIENT_BURNS : SERVER_BURNS;
    }
}
