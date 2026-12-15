package com.antiwither.client;

import com.antiwither.AntiWitherMod;
import com.antiwither.BlueFireballEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class BlueFireballRenderer extends EntityRenderer<BlueFireballEntity> {
    private static final ResourceLocation TEXTURE = AntiWitherMod.id("textures/entity/blue_fireball.png");
    private final ModelPart root, core, shell;

    public BlueFireballRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.root = ctx.bakeLayer(ExtraModels.FIREBALL);
        this.core = root.getChild("core");
        this.shell = root.getChild("shell");
    }

    @Override
    public void render(BlueFireballEntity e, float yaw, float partialTick, PoseStack ps, MultiBufferSource buf, int light) {
        float t = e.tickCount + partialTick;
        core.yRot = t * 0.35F;
        core.xRot = t * 0.22F;
        shell.yRot = -t * 0.17F;
        shell.zRot = t * 0.12F;
        float s = 1.6F + 0.2F * Mth.sin(t * 0.6F);
        ps.pushPose();
        ps.translate(0.0F, 0.3F, 0.0F);
        ps.scale(s, s, s);
        root.render(ps, buf.getBuffer(RenderType.eyes(TEXTURE)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
        ps.popPose();
        super.render(e, yaw, partialTick, ps, buf, light);
    }

    @Override
    public ResourceLocation getTextureLocation(BlueFireballEntity e) { return TEXTURE; }
}
