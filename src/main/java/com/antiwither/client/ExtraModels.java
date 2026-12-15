package com.antiwither.client;

import com.antiwither.AntiWitherMod;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Modelos propios: nucleo de la bola de fuego y cristal del campo de energia. */
public final class ExtraModels {
    public static final ModelLayerLocation FIREBALL = new ModelLayerLocation(AntiWitherMod.id("blue_fireball"), "main");
    public static final ModelLayerLocation SHIELD = new ModelLayerLocation(AntiWitherMod.id("field_shield"), "main");

    public static LayerDefinition fireballLayer() {
        MeshDefinition m = new MeshDefinition();
        PartDefinition r = m.getRoot();
        r.addOrReplaceChild("core", CubeListBuilder.create().texOffs(0, 0).addBox(-3F, -3F, -3F, 6F, 6F, 6F), PartPose.ZERO);
        r.addOrReplaceChild("shell", CubeListBuilder.create().texOffs(0, 12).addBox(-5F, -5F, -5F, 10F, 10F, 10F), PartPose.ZERO);
        return LayerDefinition.create(m, 64, 32);
    }

    public static LayerDefinition shieldLayer() {
        MeshDefinition m = new MeshDefinition();
        PartDefinition r = m.getRoot();
        for (String n : new String[] {"c1", "c2", "c3"}) {
            r.addOrReplaceChild(n, CubeListBuilder.create().texOffs(0, 0).addBox(-13F, -13F, -13F, 26F, 26F, 26F), PartPose.offset(0F, 10F, 0F));
        }
        return LayerDefinition.create(m, 128, 64);
    }

    private ExtraModels() {}
}
