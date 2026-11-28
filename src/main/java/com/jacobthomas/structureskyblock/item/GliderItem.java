package com.jacobthomas.structureskyblock.item;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * A chest piece that tears after its flight time and has to be repaired with its material. Durability is seconds of
 * flight plus the torn point, so the bar shows how much is left. In the last {@link #SHAKY_SECONDS} the glide wobbles to warn that it is about to tear.
 *
 * <p>Wings fly like an elytra. Plain gliders drift: they hold a slow speed toward where the wearer faces and descend at
 * a fixed rate no matter the pitch, so looking down never dives. Boosts on a glider lift instead of pushing forward.
 * Descent and lift are separate stats.
 */
public final class GliderItem extends Item {
    /** Blocks per tick. About 5.5 blocks forward for every block of default descent. */
    public static final double DRIFT_SPEED = 0.55;
    /** Default descent. A glider's own descent can be higher (falls faster) or negative (rises). */
    public static final double DRIFT_SINK = GliderFlight.DEFAULT_DESCENT;
    private static final double DRIFT_TURN = 0.1;
    private static final double DRIFT_SETTLE = 0.1;

    public static final int SHAKY_SECONDS = 2;
    private static final float SHAKE_YAW = 2.5F;
    private static final float SHAKE_PITCH = 1.5F;
    private static final double SHAKE_BOB = 0.05;

    /** A firework on a 1x-lift glider climbs toward this instead of shoving along the look direction. */
    private static final double FIREWORK_CLIMB = 0.6;
    private static final double FIREWORK_EASE = 0.3;

    private static final int TOOLTIP_BAR = 10;

    private static final Map<UUID, Integer> FLIGHT_TICKS = new HashMap<>();
    private static final Map<UUID, Integer> SNEAK_TICKS = new HashMap<>();
    /** Long enough that a quick tap of sneak does not drop anyone by accident. */
    private static final int LET_GO_TICKS = 10;

    private final GliderFlight flight;

    public GliderItem(GliderFlight flight, Properties properties) {
        // Vanilla refuses to glide on the last point of durability and shows it as broken, so that point is not flight time.
        super(properties.durability(flight.seconds() + 1));
        this.flight = flight;
    }

    public GliderFlight flight() {
        return this.flight;
    }

    /** The lift multiplier of the glider the entity is drifting on, or 0 when it is not drifting. */
    public static double driftLift(LivingEntity entity) {
        return entity.isFallFlying() && entity.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof GliderItem glider ? glider.flight.lift() : 0;
    }

    public static boolean isDrifting(LivingEntity entity) {
        return driftLift(entity) > 0;
    }

    /** Replaces elytra physics for a plain glider: ease toward the drift speed along the facing, and toward its descent. */
    public static Vec3 drift(LivingEntity entity, Vec3 movement) {
        GliderFlight flight = entity.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof GliderItem glider ? glider.flight : GliderFlight.WOOD;
        double speed = DRIFT_SPEED * flight.speed();
        double descent = flight.descent();
        double yaw = Math.toRadians(entity.getYRot());
        double x = movement.x + (-Math.sin(yaw) * speed - movement.x) * DRIFT_TURN;
        double z = movement.z + (Math.cos(yaw) * speed - movement.z) * DRIFT_TURN;
        double y = movement.y + (-descent - movement.y) * DRIFT_SETTLE;
        return new Vec3(x, y, z);
    }

    public static Vec3 fireworkLift(Vec3 movement, double lift) {
        return new Vec3(movement.x, movement.y + (FIREWORK_CLIMB * lift - movement.y) * FIREWORK_EASE, movement.z);
    }

    /** One tick of vanilla's firework push on an elytra flyer. */
    public static Vec3 fireworkBoost(Vec3 movement, Vec3 look) {
        return movement.add(look.scale(0.1).add(look.scale(1.5).subtract(movement).scale(0.5)));
    }

    /** Wear is counted in {@link #onPlayerTick} so the shaky warning and the tooltip share one clock. */
    @Override
    public void onGlideDamage(ItemStack stack, LivingEntity wearer, EquipmentSlot slot) {}

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        int left = secondsLeft(stack);
        int total = stack.getMaxDamage() - 1;
        float fraction = left / (float) total;
        ChatFormatting color = fraction > 0.5F ? ChatFormatting.GREEN : fraction > 0.2F ? ChatFormatting.YELLOW : ChatFormatting.RED;
        int filled = left > 0 ? Math.max(1, Math.round(fraction * TOOLTIP_BAR)) : 0;
        Component bar = Component.literal("■".repeat(filled)).withStyle(color)
            .append(Component.literal("■".repeat(TOOLTIP_BAR - filled)).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.accept(Component.translatable("item.structureskyblock.glider.left", bar,
            Component.literal(String.valueOf(left)).withStyle(color), total).withStyle(ChatFormatting.GRAY));

        if (this.flight.lift() > 0) {
            tooltip.accept(Component.translatable("item.structureskyblock.glider.lift",
                Component.literal("↑".repeat(Math.max(1, (int) Math.ceil(this.flight.lift())))).withStyle(ChatFormatting.AQUA),
                Component.literal(multiplier(this.flight.lift())).withStyle(ChatFormatting.AQUA)).withStyle(ChatFormatting.GRAY));
            double descent = this.flight.descent() / DRIFT_SINK;
            if (descent > 0 && descent != 1) {
                tooltip.accept(Component.translatable("item.structureskyblock.glider.descent",
                    Component.literal("↓".repeat(Math.max(1, (int) Math.ceil(descent)))).withStyle(ChatFormatting.RED),
                    Component.literal(multiplier(descent)).withStyle(ChatFormatting.RED)).withStyle(ChatFormatting.GRAY));
            }
            if (this.flight.speed() != 1) {
                tooltip.accept(Component.translatable("item.structureskyblock.glider.speed",
                    Component.literal("»".repeat((int) Math.ceil(this.flight.speed()))).withStyle(ChatFormatting.GOLD),
                    Component.literal(multiplier(this.flight.speed())).withStyle(ChatFormatting.GOLD)).withStyle(ChatFormatting.GRAY));
            }
            String drift = this.flight.descent() < 0 ? "item.structureskyblock.glider.rise" : "item.structureskyblock.glider.drift";
            tooltip.accept(Component.translatable(drift).withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.accept(Component.translatable("item.structureskyblock.glider.wings").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        tooltip.accept(Component.translatable("item.structureskyblock.glider.let_go").withStyle(ChatFormatting.DARK_GRAY));
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        ItemStack stack = player.getItemBySlot(EquipmentSlot.CHEST);
        boolean flying = player.isFallFlying() && stack.getItem() instanceof GliderItem;
        if (player.level().isClientSide()) {
            if (flying) shake(player, stack);
            return;
        }

        UUID id = player.getUUID();
        if (!flying) {
            FLIGHT_TICKS.remove(id);
            return;
        }
        int ticks = FLIGHT_TICKS.getOrDefault(id, 0) + 1;
        if (ticks < 20) {
            FLIGHT_TICKS.put(id, ticks);
            return;
        }
        FLIGHT_TICKS.put(id, 0);
        stack.hurtAndBreak(1, player, EquipmentSlot.CHEST);
        if (!(player.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof GliderItem)) {
            FLIGHT_TICKS.remove(id);
            player.stopFallFlying();
        }
    }

    /** Holding sneak for {@link #LET_GO_TICKS} while flying on anything drops out of the glide. Jump opens it again. */
    public static void onLetGoTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) return;
        UUID id = player.getUUID();
        if (!player.isFallFlying() || !player.isShiftKeyDown()) {
            SNEAK_TICKS.remove(id);
            return;
        }
        int ticks = SNEAK_TICKS.getOrDefault(id, 0) + 1;
        if (ticks < LET_GO_TICKS) {
            SNEAK_TICKS.put(id, ticks);
            return;
        }
        SNEAK_TICKS.remove(id);
        player.stopFallFlying();
    }

    public static int secondsLeft(ItemStack stack) {
        return Math.max(0, stack.getMaxDamage() - stack.getDamageValue() - 1);
    }

    private static String multiplier(double value) {
        // Round off binary float noise so 0.15/0.1 shows as 1.5×, not 1.5000000000000002×.
        double rounded = Math.rint(value * 100) / 100;
        return (rounded == (long) rounded ? Long.toString((long) rounded) : Double.toString(rounded)) + "×";
    }

    /** Wobbles the view and the glide in the last seconds, harder as the end gets closer. */
    private static void shake(Player player, ItemStack stack) {
        int left = secondsLeft(stack);
        if (left > SHAKY_SECONDS) return;
        float strength = (SHAKY_SECONDS + 1 - left) / (float) SHAKY_SECONDS;
        var random = player.getRandom();
        player.setYRot(player.getYRot() + (random.nextFloat() - 0.5F) * 2 * SHAKE_YAW * strength);
        player.setXRot(player.getXRot() + (random.nextFloat() - 0.5F) * 2 * SHAKE_PITCH * strength);
        player.setDeltaMovement(player.getDeltaMovement().add(0, (random.nextDouble() - 0.5) * 2 * SHAKE_BOB * strength, 0));
    }
}
