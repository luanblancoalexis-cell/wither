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
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;

public class AntiWitherMod implements ModInitializer {
    public static final String MOD_ID = "antiwither";

    public static EntityType<AntiWitherEntity> ANTI_WITHER;
    public static EntityType<BlueFireballEntity> BLUE_FIREBALL;
    public static Item BLUE_FIREBALL_ITEM;
    public static Item SPAWN_EGG;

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
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.SPAWN_EGGS).register(e -> e.accept(SPAWN_EGG));
    }
}
