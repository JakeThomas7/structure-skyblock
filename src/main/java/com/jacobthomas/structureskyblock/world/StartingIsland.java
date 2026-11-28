package com.jacobthomas.structureskyblock.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.ChunkAccess;

/** Exact block layout copied from the player's starting islands in the latest dev world. */
final class StartingIsland {
    static final BlockPos SPAWN = new BlockPos(1, 225, 0);
    private static final String RESOURCE = "/data/structureskyblock/starting_island.json";
    private static final Layout LAYOUT = load();

    private StartingIsland() {}

    static void place(WorldGenLevel level, ChunkAccess chunk) {
        ChunkPos chunkPos = chunk.getPos();
        for (PlacedBlock block : LAYOUT.blocks()) {
            if (block.pos().getX() > -6 && chunkPos.equals(ChunkPos.containing(block.pos()))) {
                level.setBlock(block.pos(), block.state(), 2);
            }
        }
    }

    static void placeExtraChestIsland(ServerLevel level, BlockPos chestPos) {
        BlockPos offset = chestPos.subtract(LAYOUT.chestPos());
        for (PlacedBlock block : LAYOUT.blocks()) {
            // The small island is the isolated patch west of the tree island in the saved world.
            if (block.pos().getX() <= -6) {
                level.setBlock(block.pos().offset(offset), block.state(), 3);
            }
        }
        if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
            for (ChestItem item : LAYOUT.chestItems()) {
                chest.setItem(item.slot(), item.stack().copy());
            }
        }
    }

    private static Layout load() {
        try (var stream = StartingIsland.class.getResourceAsStream(RESOURCE)) {
            if (stream == null) throw new IllegalStateException("Missing " + RESOURCE);
            JsonObject root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            List<PlacedBlock> blocks = new ArrayList<>();
            for (var element : root.getAsJsonArray("blocks")) {
                JsonObject entry = element.getAsJsonObject();
                JsonObject saved = entry.getAsJsonObject("state");
                Block block = BuiltInRegistries.BLOCK.getValue(Identifier.parse(saved.get("id").getAsString()));
                if (block == null) throw new IllegalStateException("Unknown starting island block: " + saved);
                BlockState state = block.defaultBlockState();
                if (saved.has("properties")) {
                    for (var propertyEntry : saved.getAsJsonObject("properties").entrySet()) {
                        Property<?> property = block.getStateDefinition().getProperty(propertyEntry.getKey());
                        if (property == null) throw new IllegalStateException("Unknown starting island property: " + propertyEntry);
                        state = setProperty(state, property, propertyEntry.getValue().getAsString());
                    }
                }
                blocks.add(new PlacedBlock(pos(entry.getAsJsonArray("pos")), state));
            }
            blocks.sort(Comparator.comparingInt(entry -> entry.pos().getY()));
            JsonObject chest = root.getAsJsonObject("chest");
            List<ChestItem> items = new ArrayList<>();
            for (var element : chest.getAsJsonArray("items")) {
                JsonObject entry = element.getAsJsonObject();
                var item = BuiltInRegistries.ITEM.getValue(Identifier.parse(entry.get("id").getAsString()));
                if (item == null) throw new IllegalStateException("Unknown starting chest item: " + entry);
                items.add(new ChestItem(entry.get("Slot").getAsInt(), new ItemStack(item, entry.get("count").getAsInt())));
            }
            return new Layout(List.copyOf(blocks), pos(chest.getAsJsonArray("pos")), List.copyOf(items));
        } catch (Exception exception) {
            throw new IllegalStateException("Could not load the saved starting island", exception);
        }
    }

    private static BlockPos pos(JsonArray array) {
        return new BlockPos(array.get(0).getAsInt(), array.get(1).getAsInt(), array.get(2).getAsInt());
    }

    private static <T extends Comparable<T>> BlockState setProperty(BlockState state, Property<T> property, String value) {
        return state.setValue(property, property.getValue(value).orElseThrow(
            () -> new IllegalStateException("Invalid starting island block state " + property.getName() + "=" + value)));
    }

    private record PlacedBlock(BlockPos pos, BlockState state) {}
    private record ChestItem(int slot, ItemStack stack) {}
    private record Layout(List<PlacedBlock> blocks, BlockPos chestPos, List<ChestItem> chestItems) {}
}
