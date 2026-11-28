package com.jacobthomas.structureskyblock.item;

import com.jacobthomas.structureskyblock.StructureSkyblock;
import com.jacobthomas.structureskyblock.entity.ModEntities;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(StructureSkyblock.MODID);

    public static final DeferredItem<GliderItem> WOOD_GLIDER = glider("wood_glider", GliderFlight.WOOD, Rarity.COMMON,
        props -> props.repairable(ItemTags.PLANKS));
    public static final DeferredItem<GliderItem> STRAW_GLIDER = glider("straw_glider", GliderFlight.STRAW, Rarity.COMMON,
        props -> props.repairable(Items.WHEAT));
    public static final DeferredItem<GliderItem> SILK_GLIDER = glider("silk_glider", GliderFlight.SILK, Rarity.COMMON,
        props -> props.repairable(Items.STRING));
    public static final DeferredItem<GliderItem> REINFORCED_SILK_GLIDER = glider("reinforced_silk_glider", GliderFlight.REINFORCED_SILK,
        Rarity.UNCOMMON, props -> props.repairable(Items.STRING));
    public static final DeferredItem<GliderItem> WOOL_GLIDER = glider("wool_glider", GliderFlight.WOOL, Rarity.COMMON,
        props -> props.repairable(ItemTags.WOOL));
    public static final DeferredItem<GliderItem> LEATHER_GLIDER = glider("leather_glider", GliderFlight.LEATHER, Rarity.UNCOMMON,
        props -> props.repairable(Items.LEATHER));
    public static final DeferredItem<GliderItem> REINFORCED_GLIDER = glider("reinforced_glider", GliderFlight.REINFORCED, Rarity.UNCOMMON,
        props -> props.repairable(Items.LEATHER));
    public static final DeferredItem<GliderItem> FEATHER_GLIDER = glider("feather_glider", GliderFlight.FEATHER, Rarity.UNCOMMON,
        props -> props.repairable(Items.FEATHER));
    public static final DeferredItem<GliderItem> PHANTOM_WINGS = glider("phantom_wings", GliderFlight.PHANTOM, Rarity.RARE,
        props -> props.repairable(Items.PHANTOM_MEMBRANE));

    public static final DeferredItem<EmberPuffItem> EMBER_PUFF = ITEMS.registerItem("ember_puff", EmberPuffItem::new);
    public static final DeferredItem<RedstoneBottleItem> REDSTONE_BOTTLE = ITEMS.registerItem("redstone_bottle", RedstoneBottleItem::new,
        props -> props.stacksTo(16));
    public static final DeferredItem<VoidTotemItem> VOID_TOTEM = ITEMS.registerItem("void_totem", VoidTotemItem::new,
        props -> props.stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<GliderBreakerBoltItem> GLIDER_BREAKER_BOLT = ITEMS.registerItem("glider_breaker_bolt",
        GliderBreakerBoltItem::new, props -> props.stacksTo(64));
    public static final DeferredItem<EmberBombItem> EMBER_BOMB = ITEMS.registerItem("ember_bomb",
        EmberBombItem::new, props -> props.stacksTo(16));
    public static final DeferredItem<SeekingEmberPuffBombItem> SEEKING_EMBER_PUFF_BOMB = ITEMS.registerItem("seeking_ember_puff_bomb",
        SeekingEmberPuffBombItem::new, props -> props.stacksTo(16));

    public static final DeferredItem<SpawnEggItem> GLIDER_SKELETON_SPAWN_EGG = ITEMS.registerItem("glider_skeleton_spawn_egg",
        SpawnEggItem::new, props -> props.spawnEgg(ModEntities.GLIDER_SKELETON.get()));
    public static final DeferredItem<SpawnEggItem> GLIDER_ZOMBIE_SPAWN_EGG = ITEMS.registerItem("glider_zombie_spawn_egg",
        SpawnEggItem::new, props -> props.spawnEgg(ModEntities.GLIDER_ZOMBIE.get()));
    public static final DeferredItem<SpawnEggItem> GLIDER_CREEPER_SPAWN_EGG = ITEMS.registerItem("glider_creeper_spawn_egg",
        SpawnEggItem::new, props -> props.spawnEgg(ModEntities.GLIDER_CREEPER.get()));

    public static final DeferredItem<SpawnEggItem> ZOMBIE_LEVEL_1_EGG = raidEgg("glider_zombie_level_1_spawn_egg",
        ModEntities.GLIDER_ZOMBIE::get, 1);
    public static final DeferredItem<SpawnEggItem> ZOMBIE_LEVEL_2_EGG = raidEgg("glider_zombie_level_2_spawn_egg",
        ModEntities.GLIDER_ZOMBIE::get, 2);
    public static final DeferredItem<SpawnEggItem> ZOMBIE_LEVEL_3_EGG = raidEgg("glider_zombie_level_3_spawn_egg",
        ModEntities.GLIDER_ZOMBIE::get, 3);
    public static final DeferredItem<SpawnEggItem> SKELETON_LEVEL_1_EGG = raidEgg("glider_skeleton_level_1_spawn_egg",
        ModEntities.GLIDER_SKELETON::get, 1);
    public static final DeferredItem<SpawnEggItem> SKELETON_LEVEL_2_EGG = raidEgg("glider_skeleton_level_2_spawn_egg",
        ModEntities.GLIDER_SKELETON::get, 2);
    public static final DeferredItem<SpawnEggItem> SKELETON_LEVEL_3_EGG = raidEgg("glider_skeleton_level_3_spawn_egg",
        ModEntities.GLIDER_SKELETON::get, 3);
    public static final DeferredItem<SpawnEggItem> BOMBER_LEVEL_1_EGG = raidEgg("glider_creeper_level_1_spawn_egg",
        ModEntities.GLIDER_CREEPER::get, 1);
    public static final DeferredItem<SpawnEggItem> BOMBER_LEVEL_2_EGG = raidEgg("glider_creeper_level_2_spawn_egg",
        ModEntities.GLIDER_CREEPER::get, 2);
    public static final DeferredItem<SpawnEggItem> HUNTER_EGG = ITEMS.registerItem("glider_hunter_spawn_egg",
        SpawnEggItem::new, props -> props.spawnEgg(ModEntities.GLIDER_HUNTER.get()));

    private static final List<DeferredItem<? extends Item>> CREATIVE_ORDER = List.of(WOOD_GLIDER, STRAW_GLIDER, SILK_GLIDER,
        REINFORCED_SILK_GLIDER, WOOL_GLIDER,
        LEATHER_GLIDER, REINFORCED_GLIDER, FEATHER_GLIDER, PHANTOM_WINGS, EMBER_PUFF, REDSTONE_BOTTLE, VOID_TOTEM,
        GLIDER_BREAKER_BOLT, EMBER_BOMB, SEEKING_EMBER_PUFF_BOMB,
        ZOMBIE_LEVEL_1_EGG, ZOMBIE_LEVEL_2_EGG, ZOMBIE_LEVEL_3_EGG,
        SKELETON_LEVEL_1_EGG, SKELETON_LEVEL_2_EGG, SKELETON_LEVEL_3_EGG,
        BOMBER_LEVEL_1_EGG, BOMBER_LEVEL_2_EGG);

    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, StructureSkyblock.MODID);
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = CREATIVE_TABS.register(StructureSkyblock.MODID, () -> CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.structureskyblock"))
        .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
        .icon(() -> WOOD_GLIDER.get().getDefaultInstance())
        .displayItems((parameters, output) -> CREATIVE_ORDER.forEach(output::accept))
        .build());

    private ModItems() {}

    private static DeferredItem<SpawnEggItem> raidEgg(String name, Supplier<? extends EntityType<?>> entity, int level) {
        return ITEMS.registerItem(name, SpawnEggItem::new, props -> {
            EntityType<?> type = entity.get();
            CompoundTag tag = new CompoundTag();
            tag.putInt("RaidLevel", level);
            return props.spawnEgg(type).component(DataComponents.ENTITY_DATA, TypedEntityData.of(type, tag));
        });
    }

    private static DeferredItem<GliderItem> glider(String name, GliderFlight flight, Rarity rarity, UnaryOperator<Item.Properties> material) {
        Equippable.Builder equippable = Equippable.builder(EquipmentSlot.CHEST)
            .setEquipSound(SoundEvents.ARMOR_EQUIP_LEATHER)
            .setDamageOnHurt(false);
        // Only wings are drawn as equipment; drifting gliders show a canopy layer instead.
        if (flight.lift() == 0) {
            equippable.setAsset(ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath(StructureSkyblock.MODID, name)));
        }
        return ITEMS.registerItem(name, props -> new GliderItem(flight, props), props -> material.apply(props
            .rarity(rarity)
            .component(DataComponents.GLIDER, Unit.INSTANCE)
            .component(DataComponents.EQUIPPABLE, equippable.build())));
    }
}
