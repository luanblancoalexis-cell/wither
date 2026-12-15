package com.antiwither.client;

import com.antiwither.AntiWitherEntity;
import com.antiwither.AntiWitherMod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class AntiWitherRenderer extends MobRenderer<AntiWitherEntity, AntiWitherModel> {
    private static final ResourceLocation TEXTURE = AntiWitherMod.id("textures/entity/anti_wither.png");

    public AntiWitherRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new AntiWitherModel(ctx.bakeLayer(AntiWitherModel.LAYER_LOCATION)), 1.0F);
    }

    @Override
    protected void scale(AntiWitherEntity e, PoseStack ps, float partialTick) {
        ps.scale(2.0F, 2.0F, 2.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(AntiWitherEntity e) { return TEXTURE; }
}
