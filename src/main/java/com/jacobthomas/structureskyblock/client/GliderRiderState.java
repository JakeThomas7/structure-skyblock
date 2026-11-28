package com.jacobthomas.structureskyblock.client;

import net.minecraft.world.item.ItemStack;

/** Added to every humanoid render state: the glider being drifted on, or empty. */
public interface GliderRiderState {
    ItemStack structureskyblock$glider();

    void structureskyblock$setGlider(ItemStack glider);
}
