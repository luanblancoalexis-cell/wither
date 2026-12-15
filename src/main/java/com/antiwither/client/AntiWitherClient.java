package com.antiwither.client;

import com.antiwither.AntiWitherMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

public class AntiWitherClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityModelLayerRegistry.registerModelLayer(AntiWitherModel.LAYER_LOCATION, AntiWitherModel::createBodyLayer);
        EntityModelLayerRegistry.registerModelLayer(ExtraModels.FIREBALL, ExtraModels::fireballLayer);
        EntityModelLayerRegistry.registerModelLayer(ExtraModels.SHIELD, ExtraModels::shieldLayer);

        EntityRendererRegistry.register(AntiWitherMod.ANTI_WITHER, AntiWitherRenderer::new);
        EntityRendererRegistry.register(AntiWitherMod.BLUE_FIREBALL, BlueFireballRenderer::new);

        ParticleFactoryRegistry.getInstance().register(AntiWitherMod.BLUE_FLAME, sprites -> new GlowParticle.Provider(sprites, 0));
        ParticleFactoryRegistry.getInstance().register(AntiWitherMod.ENERGY_ORB, sprites -> new GlowParticle.Provider(sprites, 1));
        ParticleFactoryRegistry.getInstance().register(AntiWitherMod.VOID_SPARK, sprites -> new GlowParticle.Provider(sprites, 2));
    }
}
