package com.jacobthomas.structureskyblock.world;

import com.jacobthomas.structureskyblock.item.GliderFlight;
import com.jacobthomas.structureskyblock.item.GliderItem;
import java.util.Set;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;

/** Checks the sky grid keeps neighboring structures apart and End ships rare. */
public final class SkyLayoutVerification {
    private static final Set<ResourceKey<Structure>> BIG_TYPES =
        Set.of(BuiltinStructures.TRIAL_CHAMBERS, BuiltinStructures.ANCIENT_CITY, BuiltinStructures.WOODLAND_MANSION);
    private static int checks;

    public static void main(String[] args) {
        for (SkyKind kind : SkyKind.values()) {
            for (int x = -12; x <= 12; x++) {
                for (int z = -12; z <= 12; z++) {
                    int here = SkyLayout.floorY(kind, x, z);
                    int east = SkyLayout.floorY(kind, x + 1, z);
                    int south = SkyLayout.floorY(kind, x, z + 1);
                    check(gap(here, east), "east neighbor shares a height");
                    check(gap(here, south), "south neighbor shares a height");
                }
            }
        }
        check(SkyLayout.floorY(SkyKind.OVERWORLD, 0, 0) == 72, "overworld low band");
        check(SkyLayout.floorY(SkyKind.OVERWORLD, 1, 0) - SkyLayout.floorY(SkyKind.OVERWORLD, 0, 0) == 56, "one-band step");
        check(SkyLayout.pick(1L, 0, 0, SkyKind.OVERWORLD, 0) == null, "spawn column stays empty");

        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                if (x == 0 && z == 0) continue;
                SkyLayout.Choice choice = SkyLayout.pick(99L, x, z, SkyKind.OVERWORLD, 0);
                if (choice == null) continue;
                check(choice.structure() != BuiltinStructures.END_CITY, "end city near the start");
                check(choice.structure() != BuiltinStructures.STRONGHOLD, "stronghold near the start");
            }
        }

        SkyLayout.Choice landing = SkyLayout.pick(1L, 0, 0, SkyKind.END, 0);
        check(landing != null && landing.structure() == BuiltinStructures.END_CITY, "end landing is a city");
        check(landing != null && !landing.keepShip(), "landing city has no ship");
        check(landing != null && landing.floorY() == 32, "landing city is below the arrival platform");

        int cities = 0;
        int ships = 0;
        for (int x = -160; x <= 160; x++) {
            for (int z = -160; z <= 160; z++) {
                SkyLayout.Choice choice = SkyLayout.pick(7L, x, z, SkyKind.OVERWORLD, 0);
                if (choice == null || choice.structure() != BuiltinStructures.END_CITY) continue;
                cities++;
                if (choice.keepShip()) ships++;
            }
        }
        check(cities > 200, "end cities appear in the overworld");
        check(ships > cities / 80 && ships < cities / 15, "ships stay near one in forty, got " + ships + " of " + cities);

        int big = 0;
        for (int x = -40; x <= 40; x++) {
            for (int z = -40; z <= 40; z++) {
                if (!SkyLayout.isBigCell(7L, x, z)) continue;
                big++;
                check(Math.max(Math.abs(x), Math.abs(z)) >= SkyLayout.BIG_SPACING, "big structure near the start");
                SkyLayout.Choice choice = SkyLayout.pick(7L, x, z, SkyKind.OVERWORLD, 0);
                check(choice != null && BIG_TYPES.contains(choice.structure()), "big cell holds a big structure");
                for (int dx = -SkyLayout.BIG_CLEARANCE; dx <= SkyLayout.BIG_CLEARANCE; dx++) {
                    for (int dz = -SkyLayout.BIG_CLEARANCE; dz <= SkyLayout.BIG_CLEARANCE; dz++) {
                        if (dx == 0 && dz == 0) continue;
                        check(SkyLayout.pick(7L, x + dx, z + dz, SkyKind.OVERWORLD, 0) == null, "column beside a big structure is filled");
                    }
                }
            }
        }
        check(big > 10, "big structures appear, got " + big);

        int hop = (int) Math.hypot(SkyLayout.CELL_BLOCKS - 16, 56);
        double woodReach = GliderFlight.WOOD.seconds() * 20 * GliderItem.DRIFT_SPEED * GliderFlight.WOOD.speed();
        check(woodReach >= hop && woodReach <= 120, "wood glider reaches one hop and then stops, got " + woodReach);
        check(GliderFlight.WOOD.descent() > GliderItem.DRIFT_SINK && GliderFlight.WOOD.lift() < 1 && GliderFlight.WOOD.lift() > 0.5,
            "wood sinks harder and lifts a bit less");
        GliderFlight[] tiers = {GliderFlight.STRAW, GliderFlight.WOOD, GliderFlight.WOOL, GliderFlight.LEATHER, GliderFlight.REINFORCED};
        for (int i = 1; i < tiers.length; i++) {
            check(tiers[i - 1].seconds() * tiers[i - 1].speed() < tiers[i].seconds() * tiers[i].speed(), "glider tier " + i + " reaches farther");
        }
        check(GliderFlight.LEATHER.speed() > 1, "leather is the fast glider");
        check(GliderFlight.FEATHER.descent() < 0 && GliderFlight.FEATHER.speed() > 1, "feather drifts faster and rises");
        double hopDrop = (SkyLayout.CELL_BLOCKS - 16) * GliderItem.DRIFT_SINK / GliderItem.DRIFT_SPEED;
        check(hopDrop < 56, "a drifting glider crosses one gap within a height band, dropping " + hopDrop);
        double woodHopDrop = (SkyLayout.CELL_BLOCKS - 16) * GliderFlight.WOOD.descent() / GliderItem.DRIFT_SPEED;
        check(woodHopDrop < 56, "wood still crosses one gap within a height band, dropping " + woodHopDrop);
        System.out.println(checks + " sky layout checks passed (" + ships + " ships in " + cities + " end cities)");
    }

    private static boolean gap(int a, int b) {
        int difference = Math.abs(a - b);
        return difference == 56 || difference == 112;
    }

    private static void check(boolean result, String message) {
        checks++;
        if (!result) throw new AssertionError(message);
    }
}
