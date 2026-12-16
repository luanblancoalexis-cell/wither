package com.antiwither.client;

import com.antiwither.AntiWitherEntity;
import com.antiwither.AntiWitherMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class AntiWitherRenderer extends MobRenderer<AntiWitherEntity, AntiWitherModel> {
    private static final ResourceLocation TEXTURE = AntiWitherMod.id("textures/entity/anti_wither.png");
    private static final ResourceLocation AURA_TEX = AntiWitherMod.id("textures/entity/aura_swirl.png");
    private static final ResourceLocation SHIELD_TEX = AntiWitherMod.id("textures/entity/field_shield.png");

    public AntiWitherRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new AntiWitherModel(ctx.bakeLayer(AntiWitherModel.LAYER_LOCATION)), 1.0F);
        this.addLayer(new GlowLayer(this));
        this.addLayer(new AuraLayer(this, new AntiWitherModel(ctx.bakeLayer(AntiWitherModel.AURA_LAYER))));
        this.addLayer(new ShieldLayer(this, ctx.bakeLayer(ExtraModels.SHIELD)));
    }

    @Override
    protected void scale(AntiWitherEntity e, PoseStack ps, float partialTick) {
        float s = 2.0F;
        if (e.deathAnim > 0) {
            float t = e.deathAnim + partialTick, k = Math.min(1.0F, t / AntiWitherEntity.DEATH_TICKS);
            float amp = 0.02F + 0.12F * k;
            ps.translate(Mth.sin(t * 2.7F) * amp, Mth.sin(t * 3.9F) * amp * 0.5F, Mth.cos(t * 3.1F) * amp); // tiembla cada vez mas
            s *= 1.0F - 0.75F * k * k; // se desintegra (encoge)
        }
        if (e.getHealth() < e.getMaxHealth() * 0.5F) s += 0.08F * Mth.sin((e.tickCount + partialTick) * 0.4F); // late en furia
        ps.scale(s, s, s);
    }

    @Override
    public ResourceLocation getTextureLocation(AntiWitherEntity e) { return TEXTURE; }

    /** No se dibuja nada del jefe hasta que cae el rayo de la aparicion. */
    @Override
    public boolean shouldRender(AntiWitherEntity e, Frustum frustum, double x, double y, double z) {
        return !e.isIntroActive() && super.shouldRender(e, frustum, x, y, z);
    }

    /** Brillo azul pulsante sobre el modelo cuando esta furioso (<50% vida) o en campo de energia. */
    static class GlowLayer extends RenderLayer<AntiWitherEntity, AntiWitherModel> {
        GlowLayer(RenderLayerParent<AntiWitherEntity, AntiWitherModel> parent) { super(parent); }

        @Override
        public void render(PoseStack ps, MultiBufferSource buf, int light, AntiWitherEntity e, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            boolean strong = e.getHealth() < e.getMaxHealth() * 0.5F || e.isFieldActive();
            int a = strong ? (int) (110 + 60 * Mth.sin(ageInTicks * 0.2F)) : (int) (55 + 30 * Mth.sin(ageInTicks * 0.15F));
            getParentModel().renderToBuffer(ps, buf.getBuffer(RenderType.eyes(TEXTURE)),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, (a << 24) | 0xFFFFFF);
        }
    }

    /** Aura azulada giratoria alrededor del cuerpo (como el creeper cargado), siempre activa. */
    static class AuraLayer extends RenderLayer<AntiWitherEntity, AntiWitherModel> {
        private final AntiWitherModel aura;

        AuraLayer(RenderLayerParent<AntiWitherEntity, AntiWitherModel> parent, AntiWitherModel aura) {
            super(parent);
            this.aura = aura;
        }

        @Override
        public void render(PoseStack ps, MultiBufferSource buf, int light, AntiWitherEntity e, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            boolean strong = e.getHealth() < e.getMaxHealth() * 0.5F || e.isFieldActive();
            float pulse = 0.5F + 0.5F * Mth.sin(ageInTicks * 0.12F);
            float k = (strong ? 0.85F : 0.55F) + 0.15F * pulse;
            int r = (int) (150 * k), g = (int) (215 * k), b = (int) (255 * k);
            aura.setupAnim(e, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            float off = ageInTicks * 0.01F;
            VertexConsumer vc = buf.getBuffer(RenderType.energySwirl(AURA_TEX, off % 1.0F, (ageInTicks * 0.012F) % 1.0F));
            aura.renderToBuffer(ps, vc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFF000000 | (r << 16) | (g << 8) | b);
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
