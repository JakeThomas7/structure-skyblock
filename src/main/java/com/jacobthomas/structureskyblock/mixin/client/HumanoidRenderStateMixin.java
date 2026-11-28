package com.jacobthomas.structureskyblock.mixin.client;

import com.jacobthomas.structureskyblock.client.GliderRiderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(HumanoidRenderState.class)
public abstract class HumanoidRenderStateMixin implements GliderRiderState {
    @Unique
    private ItemStack structureskyblock$glider = ItemStack.EMPTY;

    @Override
    public ItemStack structureskyblock$glider() {
        return this.structureskyblock$glider;
    }

    @Override
    public void structureskyblock$setGlider(ItemStack glider) {
        this.structureskyblock$glider = glider;
    }
}
