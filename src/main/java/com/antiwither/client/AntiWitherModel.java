package com.antiwither.client;

import com.antiwither.AntiWitherEntity;
import com.antiwither.AntiWitherMod;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

public class AntiWitherModel extends HierarchicalModel<AntiWitherEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(AntiWitherMod.id("anti_wither"), "main");
    private final ModelPart root, head1, head2, head3;

    public AntiWitherModel(ModelPart root) {
        this.root = root;
        ModelPart body1 = root.getChild("body1");
        this.head1 = body1.getChild("head1");
        this.head2 = body1.getChild("head2");
        this.head3 = body1.getChild("head3");
    }

    public static final ModelLayerLocation AURA_LAYER = new ModelLayerLocation(AntiWitherMod.id("anti_wither"), "aura");

    public static LayerDefinition createBodyLayer() { return createBodyLayer(CubeDeformation.NONE); }

    public static LayerDefinition createBodyLayer(CubeDeformation d) {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition body1 = partdefinition.addOrReplaceChild("body1", CubeListBuilder.create().texOffs(0, 16).addBox(-10.0F, 3.9F, -0.5F, 20.0F, 3.0F, 3.0F, d), PartPose.offset(0.0F, 0.0F, 0.0F));

        body1.addOrReplaceChild("body2", CubeListBuilder.create().texOffs(0, 22).addBox(0.0F, 0.0F, 0.0F, 3.0F, 10.0F, 3.0F, d)
        .texOffs(24, 22).addBox(-4.0F, 1.5F, 0.5F, 11.0F, 2.0F, 2.0F, d)
        .texOffs(24, 22).addBox(-4.0F, 4.0F, 0.5F, 11.0F, 2.0F, 2.0F, d)
        .texOffs(24, 22).addBox(-4.0F, 6.5F, 0.5F, 11.0F, 2.0F, 2.0F, d), PartPose.offset(-2.0F, 6.9F, -0.5F));

        body1.addOrReplaceChild("body3", CubeListBuilder.create().texOffs(12, 22).addBox(0.0F, 0.0F, 0.0F, 3.0F, 6.0F, 3.0F, d), PartPose.offset(-2.0F, 16.9F, -0.5F));

        body1.addOrReplaceChild("head3", CubeListBuilder.create().texOffs(32, 0).addBox(-4.0F, -4.0F, -4.0F, 6.0F, 6.0F, 6.0F, d), PartPose.offset(10.0F, 4.0F, 0.0F));

        body1.addOrReplaceChild("head2", CubeListBuilder.create().texOffs(32, 0).addBox(-4.0F, -4.0F, -4.0F, 6.0F, 6.0F, 6.0F, d), PartPose.offset(-8.0F, 4.0F, 0.0F));

        body1.addOrReplaceChild("head1", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -4.0F, -4.0F, 8.0F, 8.0F, 8.0F, d), PartPose.offset(0.0F, 0.0F, 0.0F));

        return LayerDefinition.create(meshdefinition, 64, 64);
    }

    @Override public ModelPart root() { return root; }

    @Override
    public void setupAnim(AntiWitherEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.root().getAllParts().forEach(ModelPart::resetPose);

        float yaw = netHeadYaw * Mth.DEG_TO_RAD;
        float pitch = headPitch * Mth.DEG_TO_RAD;
        head1.yRot = yaw;
        head1.xRot = pitch;
        // las cabezas laterales miran al objetivo pero cada una se mueve por su cuenta
        head2.yRot = yaw * 0.8F + Mth.sin(ageInTicks * 0.07F) * 0.35F;
        head2.xRot = pitch + Mth.cos(ageInTicks * 0.05F) * 0.15F;
        head3.yRot = yaw * 0.8F + Mth.cos(ageInTicks * 0.06F) * 0.35F;
        head3.xRot = pitch + Mth.sin(ageInTicks * 0.045F) * 0.15F;

        this.animate(entity.idleState, AntiWitherAnimation.idle, ageInTicks);
    }
}
