package com.antiwither.client;

import com.antiwither.AntiWitherEntity;
import com.antiwither.AntiWitherMod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class AntiWitherRenderer extends MobRenderer<AntiWitherEntity, AntiWitherModel> {
    private static final ResourceLocation TEXTURE = AntiWitherMod.id("textures/entity/anti_wither.png");
    private static final ResourceLocation SHIELD_TEX = AntiWitherMod.id("textures/entity/field_shield.png");

    public AntiWitherRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new AntiWitherModel(ctx.bakeLayer(AntiWitherModel.LAYER_LOCATION)), 1.0F);
        this.addLayer(new GlowLayer(this));
        this.addLayer(new ShieldLayer(this, ctx.bakeLayer(ExtraModels.SHIELD)));
    }

    @Override
    protected void scale(AntiWitherEntity e, PoseStack ps, float partialTick) {
        float s = 2.0F;
        if (e.getHealth() < e.getMaxHealth() * 0.5F) s += 0.08F * Mth.sin((e.tickCount + partialTick) * 0.4F); // late en furia
        ps.scale(s, s, s);
    }

    @Override
    public ResourceLocation getTextureLocation(AntiWitherEntity e) { return TEXTURE; }

    /** Brillo azul pulsante sobre el modelo cuando esta furioso (<50% vida) o en campo de energia. */
    static class GlowLayer extends RenderLayer<AntiWitherEntity, AntiWitherModel> {
        GlowLayer(RenderLayerParent<AntiWitherEntity, AntiWitherModel> parent) { super(parent); }

        @Override
        public void render(PoseStack ps, MultiBufferSource buf, int light, AntiWitherEntity e, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (e.getHealth() >= e.getMaxHealth() * 0.5F && !e.isFieldActive()) return;
            int a = (int) (70 + 50 * Mth.sin(ageInTicks * 0.2F));
            getParentModel().renderToBuffer(ps, buf.getBuffer(RenderType.eyes(TEXTURE)),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, (a << 24) | 0xFFFFFF);
        }
    }

    /** Cristal giratorio (3 cubos rotados) mientras el campo de energia esta activo. */
    static class ShieldLayer extends RenderLayer<AntiWitherEntity, AntiWitherModel> {
        private final ModelPart root, c1, c2, c3;

        ShieldLayer(RenderLayerParent<AntiWitherEntity, AntiWitherModel> parent, ModelPart root) {
            super(parent);
            this.root = root;
            this.c1 = root.getChild("c1");
            this.c2 = root.getChild("c2");
            this.c3 = root.getChild("c3");
        }

        @Override
        public void render(PoseStack ps, MultiBufferSource buf, int light, AntiWitherEntity e, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (!e.isFieldActive()) return;
            float t = ageInTicks;
            c1.xRot = t * 0.03F;  c1.yRot = t * 0.05F;
            c2.yRot = -t * 0.04F; c2.zRot = 0.785F + t * 0.03F;
            c3.xRot = 0.785F - t * 0.02F; c3.yRot = 0.785F + t * 0.045F;
            float s = 1.0F + 0.06F * Mth.sin(t * 0.3F);
            ps.pushPose();
            ps.scale(s, s, s);
            root.render(ps, buf.getBuffer(RenderType.eyes(SHIELD_TEX)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
            ps.popPose();
        }
    }
}
