package com.jacobthomas.structureskyblock.mixin.client;

import com.jacobthomas.structureskyblock.client.GliderRiderState;
import com.jacobthomas.structureskyblock.item.GliderItem;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Players and humanoid mobs drifting on a glider render standing, not tilted into an elytra dive. */
@Mixin(HumanoidMobRenderer.class)
public abstract class HumanoidMobRendererMixin {
    @Inject(method = "extractHumanoidRenderState", at = @At("TAIL"))
    private static void structureskyblock$hangUpright(LivingEntity entity, HumanoidRenderState state, float partialTicks,
        ItemModelResolver itemModelResolver, CallbackInfo callback) {
        boolean drifting = GliderItem.isDrifting(entity);
        ((GliderRiderState) state).structureskyblock$setGlider(drifting ? entity.getItemBySlot(EquipmentSlot.CHEST) : ItemStack.EMPTY);
        if (drifting) {
            state.isFallFlying = false;
            state.speedValue = 1.0F;
        }
    }
}
