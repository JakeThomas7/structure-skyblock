package com.jacobthomas.structureskyblock.entity;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Marker for sky glider raiders that share a patrol center when spawned as a group. */
public interface SkyGliderMob {
    void setPatrolCenter(Vec3 center);

    /** Opens or closes the fall-flying flag used by the shared glide AI. */
    void setGliderFlying(boolean flying);

    /** Attack-fleet members glide in from far out instead of idling on a patrol. */
    default void setFleetMember(boolean fleet) {}

    default boolean isFleetMember() {
        return false;
    }

    /** One-time end-portal garrison; they persist and skip the distance despawn. */
    default void setPortalGuard(boolean guard) {}

    default boolean isPortalGuard() {
        return false;
    }

    /** Starts the inbound glide toward a player for attack fleets. */
    default void beginInbound() {}

    /** Keeps a fleet aimed at its intended player even through walls or creative mode. */
    default void setFleetTarget(ServerPlayer player) {}

    /** Selects the equipment tier of a wave member. */
    default void setRaidLevel(int level) {}

    default int raidLevel() { return 2; }
}
