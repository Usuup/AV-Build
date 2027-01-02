package com.usuup.arcanevault;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.Identifier;

public final class StrangerGlowModel extends EntityModel<StrangerRenderState> {
    public static final ModelLayerLocation HEAD_LAYER = layer("the_stranger_head_glow");
    public static final ModelLayerLocation ORBIT_1_LAYER = layer("the_stranger_orbit_1_glow");
    public static final ModelLayerLocation ORBIT_2_LAYER = layer("the_stranger_orbit_2_glow");
    public static final ModelLayerLocation ORBIT_3_LAYER = layer("the_stranger_orbit_3_glow");
    private final ModelPart glow;
    private final int orbitIndex;

    public StrangerGlowModel(ModelPart root, int orbitIndex) {
        super(root);
        this.glow = root.getChild("glow");
        this.orbitIndex = orbitIndex;
    }

    private static ModelLayerLocation layer(String path) {
        return new ModelLayerLocation(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, path), "main");
    }

    public static LayerDefinition createHeadLayer() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("glow", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-4, -8, -4, 8, 8, 8), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition createOrbitLayer(int index) {
        int u = index * 8;
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("glow", CubeListBuilder.create().texOffs(u, 32)
                .addBox(-1, -1, -1, 2, 2, 2), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(StrangerRenderState state) {
        if (orbitIndex < 0) {
            glow.xRot = state.xRot * ((float) Math.PI / 180.0F);
            glow.yRot = state.yRot * ((float) Math.PI / 180.0F);
            return;
        }
        float angle = state.ageInTicks * 0.075F + orbitIndex * (float) (Math.PI * 2.0D / 3.0D);
        glow.x = (float) Math.cos(angle) * 5.0F;
        glow.z = (float) Math.sin(angle) * 5.0F;
        glow.y = -2.0F + (float) Math.sin(state.ageInTicks * 0.09F + angle) * 0.35F;
        glow.yRot = angle;
        glow.xRot = (float) Math.sin(angle) * 0.12F;
    }
}
