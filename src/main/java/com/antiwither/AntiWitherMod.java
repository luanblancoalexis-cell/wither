package com.antiwither;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;

public class AntiWitherMod implements ModInitializer {
    public static final String MOD_ID = "antiwither";

    public static EntityType<AntiWitherEntity> ANTI_WITHER;
    public static EntityType<BlueFireballEntity> BLUE_FIREBALL;
    public static Item BLUE_FIREBALL_ITEM;
    public static Item SPAWN_EGG;
    public static Block SOUL_BLOCK;
    public static Block SOUL_BEACON;
    public static Item SOUL_NETHER_STAR;

    // Particulas propias
    public static SimpleParticleType BLUE_FLAME;
    public static SimpleParticleType ENERGY_ORB;
    public static SimpleParticleType VOID_SPARK;

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        BLUE_FLAME = Registry.register(BuiltInRegistries.PARTICLE_TYPE, id("blue_flame"), FabricParticleTypes.simple());
        ENERGY_ORB = Registry.register(BuiltInRegistries.PARTICLE_TYPE, id("energy_orb"), FabricParticleTypes.simple());
        VOID_SPARK = Registry.register(BuiltInRegistries.PARTICLE_TYPE, id("void_spark"), FabricParticleTypes.simple());

        ANTI_WITHER = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("anti_wither"),
                EntityType.Builder.of(AntiWitherEntity::new, MobCategory.MONSTER)
                        .sized(2.0F, 3.6F).fireImmune().clientTrackingRange(10).build("anti_wither"));

        BLUE_FIREBALL = Registry.register(BuiltInRegistries.ENTITY_TYPE, id("blue_fireball"),
                EntityType.Builder.<BlueFireballEntity>of(BlueFireballEntity::new, MobCategory.MISC)
                        .sized(0.8F, 0.8F).clientTrackingRange(8).updateInterval(2).build("blue_fireball"));

        FabricDefaultAttributeRegistry.register(ANTI_WITHER, AntiWitherEntity.createAttributes());

        BLUE_FIREBALL_ITEM = Registry.register(BuiltInRegistries.ITEM, id("blue_fireball"), new Item(new Item.Properties()));

        SPAWN_EGG = Registry.register(BuiltInRegistries.ITEM, id("anti_wither_spawn_egg"),
                new SpawnEggItem(ANTI_WITHER, 0x9AD7FF, 0x1E4FB8, new Item.Properties()));
        SOUL_BLOCK = Registry.register(BuiltInRegistries.BLOCK, id("soul_block"),
                new SoulBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(3.0F, 6.0F)
                        .sound(SoundType.STONE).lightLevel(s -> 7)));
        SOUL_BEACON = Registry.register(BuiltInRegistries.BLOCK, id("soul_beacon"),
                new SoulBeaconBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(3.0F)
                        .sound(SoundType.GLASS).lightLevel(s -> 15)));
        Item soulBlockItem = Registry.register(BuiltInRegistries.ITEM, id("soul_block"), new BlockItem(SOUL_BLOCK, new Item.Properties()));
        Item soulBeaconItem = Registry.register(BuiltInRegistries.ITEM, id("soul_beacon"),
                new BlockItem(SOUL_BEACON, new Item.Properties().rarity(Rarity.EPIC)));
        SOUL_NETHER_STAR = Registry.register(BuiltInRegistries.ITEM, id("soul_nether_star"),
                new Item(new Item.Properties().rarity(Rarity.EPIC).fireResistant().component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true)));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.INGREDIENTS).register(e -> e.accept(SOUL_NETHER_STAR));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.BUILDING_BLOCKS).register(e -> e.accept(soulBlockItem));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(e -> e.accept(soulBeaconItem));
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.SPAWN_EGGS).register(e -> e.accept(SPAWN_EGG));
    }
}
