package com.jacobthomas.structureskyblock.item;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * A single-use handful of embers. On wings it adds a gentle push for a few seconds, never past {@link #MAX_SPEED}. On a
 * plain glider the warm air lifts straight up instead.
 */
public final class EmberPuffItem extends Item {
    public static final int BURN_TICKS = 50;
    /** Elytra drag takes about 1% of speed each tick, roughly 0.01 at cruising speed, so the push has to clear that. */
    private static final double PUSH = 0.025;
    private static final double LIFT = 0.004;
    private static final double MAX_SPEED = 1.3;
    /** Scaled by the glider's lift. At 1x it levels out near 0.17 blocks per tick of climb against the glider's settling. */
    private static final double GLIDER_LIFT = 0.03;
    private static final double GLIDER_MAX_CLIMB = 0.3;

    // The client and the integrated server tick on different threads, so each side keeps its own burns.
    private static final Map<UUID, Integer> CLIENT_BURNS = new HashMap<>();
    private static final Map<UUID, Integer> SERVER_BURNS = new HashMap<>();

    public EmberPuffItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isFallFlying()) return InteractionResult.PASS;

        burns(level).put(player.getUUID(), BURN_TICKS);
        if (level instanceof ServerLevel serverLevel) {
            player.getItemInHand(hand).consume(1, player);
            playPuffSound(serverLevel, player, SoundSource.PLAYERS);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("item.structureskyblock.ember_puff.tooltip"));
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

    /** One tick of a burning puff on any flyer; {@code left} is the ticks of burn remaining. */
    public static void burnTick(LivingEntity flyer, int left) {
        Vec3 look = flyer.getLookAngle();
        Vec3 motion = flyer.getDeltaMovement();
        double lift = GliderItem.driftLift(flyer);
        if (lift > 0) {
            if (motion.y < GLIDER_MAX_CLIMB * lift) flyer.setDeltaMovement(motion.add(0, GLIDER_LIFT * lift, 0));
        } else if (motion.length() < MAX_SPEED) {
            flyer.setDeltaMovement(motion.add(look.scale(PUSH)).add(0, LIFT, 0));
        }

        if (flyer.level() instanceof ServerLevel serverLevel && left % 2 == 0) {
            Vec3 behind = flyer.position().subtract(look.scale(0.8));
            serverLevel.sendParticles(ParticleTypes.SMOKE, behind.x, behind.y + 0.5, behind.z, 2, 0.1, 0.1, 0.1, 0.01);
            if (left % 6 == 0) serverLevel.sendParticles(ParticleTypes.SMALL_FLAME, behind.x, behind.y + 0.5, behind.z, 1, 0.05, 0.05, 0.05, 0.0);
        }
    }

    public static void playPuffSound(ServerLevel level, LivingEntity flyer, SoundSource source) {
        level.playSound(null, flyer.getX(), flyer.getY(), flyer.getZ(), SoundEvents.FIRECHARGE_USE,
            source, 0.4F, 1.5F + level.getRandom().nextFloat() * 0.2F);
    }

    private static Map<UUID, Integer> burns(Level level) {
        return level.isClientSide() ? CLIENT_BURNS : SERVER_BURNS;
    }
}
