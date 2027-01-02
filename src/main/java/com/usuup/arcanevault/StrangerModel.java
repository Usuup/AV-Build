package com.usuup.arcanevault;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;

public final class StrangerModel extends EntityModel<StrangerRenderState> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "the_stranger"), "main");
    private final ModelPart head, body, rightArm, leftArm, rightLeg, leftLeg;
    private final ModelPart orbit1, orbit2, orbit3;

    public StrangerModel(ModelPart root) {
        super(root);
        head = root.getChild("head");
        body = root.getChild("body");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
        orbit1 = root.getChild("orbit_1");
        orbit2 = root.getChild("orbit_2");
        orbit3 = root.getChild("orbit_3");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-4, -8, -4, 8, 8, 8), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16)
                .addBox(-4, 0, -2, 8, 12, 4), PartPose.offset(0, 0, 0));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16)
                .addBox(-3, -2, -2, 4, 12, 4), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(32, 48)
                .addBox(-1, -2, -2, 4, 12, 4), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 16)
                .addBox(-2, 0, -2, 4, 12, 4), PartPose.offset(-1.9F, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(16, 48)
                .addBox(-2, 0, -2, 4, 12, 4), PartPose.offset(1.9F, 12, 0));
        root.addOrReplaceChild("orbit_1", CubeListBuilder.create().texOffs(0, 32)
                .addBox(-1, -1, -1, 2, 2, 2), PartPose.offset(-5, -2, 0));
        root.addOrReplaceChild("orbit_2", CubeListBuilder.create().texOffs(8, 32)
                .addBox(-1, -1, -1, 2, 2, 2), PartPose.offset(0, -2, 5));
        root.addOrReplaceChild("orbit_3", CubeListBuilder.create().texOffs(16, 32)
                .addBox(-1, -1, -1, 2, 2, 2), PartPose.offset(5, -2, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(StrangerRenderState state) {
        float walk = state.walkAnimationPos;
        float amount = Math.min(1.0F, state.walkAnimationSpeed);
        float age = state.ageInTicks;
        head.xRot = state.xRot * ((float) Math.PI / 180.0F);
        head.yRot = state.yRot * ((float) Math.PI / 180.0F);
        rightArm.xRot = (float) Math.cos(walk * 0.6662F + Math.PI) * 2.0F * amount - 0.08F;
        leftArm.xRot = (float) Math.cos(walk * 0.6662F) * 2.0F * amount - 0.08F;
        rightLeg.xRot = (float) Math.cos(walk * 0.6662F) * 1.4F * amount;
        leftLeg.xRot = (float) Math.cos(walk * 0.6662F + Math.PI) * 1.4F * amount;
        float orbit = age * 0.075F;
        animateOrbit(orbit1, orbit, age);
        animateOrbit(orbit2, orbit + (float) (Math.PI * 2.0D / 3.0D), age);
        animateOrbit(orbit3, orbit + (float) (Math.PI * 4.0D / 3.0D), age);
    }

    private static void animateOrbit(ModelPart part, float angle, float age) {
        part.x = (float) Math.cos(angle) * 5.0F;
        part.z = (float) Math.sin(angle) * 5.0F;
        part.y = -2.0F + (float) Math.sin(age * 0.09F + angle) * 0.35F;
        part.yRot = angle;
        part.xRot = (float) Math.sin(angle) * 0.12F;
    }
}
