package com.jacobthomas.structureskyblock.mixin.client;

import com.jacobthomas.structureskyblock.item.VoidTotemItem;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The totem pop shows a held totem, or a plain one. A void totem pops from anywhere in the inventory, so show it. */
@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
    @Inject(method = "findTotem", at = @At("HEAD"), cancellable = true)
    private static void structureskyblock$showVoidTotem(Player player, CallbackInfoReturnable<ItemStack> callback) {
        for (InteractionHand hand : InteractionHand.values()) {
            if (player.getItemInHand(hand).has(DataComponents.DEATH_PROTECTION)) return;
        }
        ItemStack totem = VoidTotemItem.find(player);
        if (!totem.isEmpty()) callback.setReturnValue(totem);
    }
}
