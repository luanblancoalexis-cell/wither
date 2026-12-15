package com.antiwither.client;

import com.antiwither.AntiWitherMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

public class AntiWitherClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityModelLayerRegistry.registerModelLayer(AntiWitherModel.LAYER_LOCATION, AntiWitherModel::createBodyLayer);
        EntityRendererRegistry.register(AntiWitherMod.ANTI_WITHER, AntiWitherRenderer::new);
        EntityRendererRegistry.register(AntiWitherMod.BLUE_FIREBALL, ctx -> new ThrownItemRenderer<>(ctx, 3.0F, true));
    }
}
