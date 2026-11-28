package com.jacobthomas.structureskyblock;

import com.jacobthomas.structureskyblock.entity.GliderMobSpawner;
import com.jacobthomas.structureskyblock.world.SkyChunkGenerator;
import com.jacobthomas.structureskyblock.world.SkyKind;
import com.jacobthomas.structureskyblock.world.SkyRaidData;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Dev / op helpers for Structure Sky. */
public final class ModCommands {
    private ModCommands() {}

    public static void register(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("structureskyblock")
            .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
            .then(Commands.literal("spawnraiders")
                .executes(ctx -> spawnRaiders(ctx.getSource())))
            .then(Commands.literal("spawnfleet")
                .executes(ctx -> spawnFleet(ctx.getSource(), false))
                .then(Commands.literal("max")
                    .executes(ctx -> spawnFleet(ctx.getSource(), true))))
            .then(Commands.literal("challenge")
                .executes(ctx -> showChallenge(ctx.getSource()))
                .then(Commands.literal("on")
                    .executes(ctx -> setChallenge(ctx.getSource(), true)))
                .then(Commands.literal("off")
                    .executes(ctx -> setChallenge(ctx.getSource(), false)))
                .then(Commands.argument("enabled", BoolArgumentType.bool())
                    .executes(ctx -> setChallenge(ctx.getSource(), BoolArgumentType.getBool(ctx, "enabled"))))));
    }

    private static int spawnRaiders(CommandSourceStack source) {
        ServerPlayer player = requireSkyPlayer(source);
        if (player == null) return 0;

        GliderMobSpawner.SpawnReport report = GliderMobSpawner.forceSpawn(player);
        if (report == null) {
            source.sendFailure(Component.literal("No spawn site found (no open air / structure in range)."));
            return 0;
        }
        String kind = report.structure() ? "structure pair" : "open-sky solo";
        String where = Mth.floor(report.at().x) + " " + Mth.floor(report.at().y) + " " + Mth.floor(report.at().z);
        source.sendSuccess(() -> Component.literal("Spawned " + report.count() + " (" + kind + ") at " + where), true);
        return report.count();
    }

    private static int spawnFleet(CommandSourceStack source, boolean max) {
        ServerPlayer player = requireSkyPlayer(source);
        if (player == null) return 0;
        if (((SkyChunkGenerator) player.level().getChunkSource().getGenerator()).kind() == SkyKind.END) {
            source.sendFailure(Component.literal("Fleet waves are disabled in the End."));
            return 0;
        }

        GliderMobSpawner.FleetReport report = GliderMobSpawner.forceFleet(player, max);
        if (report == null) {
            source.sendFailure(Component.literal("No open air for a fleet spawn."));
            return 0;
        }
        String label = max ? "max fleet" : ("wave " + report.wave());
        source.sendSuccess(() -> Component.literal(
            "Spawned " + report.count() + " (" + label + ", " + report.bombers() + " bomber"
                + (report.bombers() == 1 ? "" : "s") + ")"), true);
        return report.count();
    }

    private static int showChallenge(CommandSourceStack source) {
        ServerPlayer player = requireSkyPlayer(source);
        if (player == null) return 0;
        boolean on = SkyRaidData.get(player.level()).isChallenge();
        source.sendSuccess(() -> Component.literal("Challenge mode is " + (on ? "on" : "off") + "."), false);
        return on ? 1 : 0;
    }

    private static int setChallenge(CommandSourceStack source, boolean enabled) {
        ServerPlayer player = requireSkyPlayer(source);
        if (player == null) return 0;
        SkyRaidData.get(player.level()).setChallenge(enabled);
        source.sendSuccess(() -> Component.literal("Challenge mode " + (enabled ? "on" : "off") + "."), true);
        return enabled ? 1 : 0;
    }

    private static @org.jspecify.annotations.Nullable ServerPlayer requireSkyPlayer(CommandSourceStack source) {
        ServerPlayer player;
        try {
            player = source.getPlayerOrException();
        } catch (Exception e) {
            source.sendFailure(Component.literal("Run this as a player."));
            return null;
        }
        if (!(player.level().getChunkSource().getGenerator() instanceof SkyChunkGenerator)) {
            source.sendFailure(Component.literal("Only works on a Structure Sky world."));
            return null;
        }
        return player;
    }
}
