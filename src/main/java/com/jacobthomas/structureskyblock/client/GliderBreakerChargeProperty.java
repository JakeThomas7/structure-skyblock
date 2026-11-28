package com.jacobthomas.structureskyblock.client;

import com.jacobthomas.structureskyblock.item.ModItems;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.select.SelectItemModelProperty;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import org.jspecify.annotations.Nullable;

/** Distinguishes a loaded glider-breaker round from regular crossbow arrows. */
public record GliderBreakerChargeProperty() implements SelectItemModelProperty<String> {
    public static final Codec<String> VALUE_CODEC = Codec.STRING;
    public static final Type<GliderBreakerChargeProperty, String> TYPE =
        Type.create(MapCodec.unit(new GliderBreakerChargeProperty()), VALUE_CODEC);

    @Override
    public String get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity owner,
        int seed, ItemDisplayContext displayContext) {
        ChargedProjectiles charged = stack.get(DataComponents.CHARGED_PROJECTILES);
        if (charged == null || charged.isEmpty()) return "none";
        if (charged.contains(ModItems.GLIDER_BREAKER_BOLT.get())) return "glider_breaker";
        return charged.contains(Items.FIREWORK_ROCKET) ? "rocket" : "arrow";
    }

    @Override
    public Codec<String> valueCodec() {
        return VALUE_CODEC;
    }

    @Override
    public Type<GliderBreakerChargeProperty, String> type() {
        return TYPE;
    }
}
