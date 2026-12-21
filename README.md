# Structure Skyblock

A NeoForge mod for Minecraft 26.3 that places vanilla structures on islands in an open sky. The **Structure Sky** world preset is separate from ordinary worlds.

Explore between islands with craftable gliders, Ember Puffs, and Bottles o' Redstone. Challenge mode adds roaming glider raiders and timed attack fleets in the Overworld and Nether. The End retains the dragon fight and does not spawn fleets.

## Play

Create a world with the **Structure Sky** preset. The starting island supplies a chest and basic equipment. Each player joining a Structure Sky world gets a separate starter chest island.

Gliders have limited flight time and can be repaired with their material. Hold sneak briefly while gliding to let go. A Void Totem can rescue you from a fall into the void.

`/structureskyblock challenge on|off` controls attack fleets. Operators can use `/structureskyblock spawnfleet` or `/structureskyblock spawnraiders` to test encounters.

## Develop

Requires Java 25. From this directory:

```sh
./gradlew build
./gradlew runClient
```

Development clients use the name `Dev` by default. To join another development client over LAN, give one client a different name:

```sh
./gradlew runClient -PdevUsername=JakeThomas7
```

The built mod jar is in `build/libs/`. Gameplay and world-generation details are recorded in [CLAUDE.md](CLAUDE.md).

The mod code is marked **All Rights Reserved** in `gradle.properties`. `TEMPLATE_LICENSE.txt` covers the NeoForge MDK template files only.
