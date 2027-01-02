package com.usuup.arcanevault;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.resources.Identifier;

/** Custom 64x64 humanoid silhouette with three independently animated orbit cubes. */
public final class StrangerModel extends EntityModel<StrangerRenderState> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "the_stranger"), "main");

    private final ModelPart head;
    private final ModelPart body;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;
    private final ModelPart orbitA;
    private final ModelPart orbitB;
    private final ModelPart orbitC;

    public StrangerModel(ModelPart root) {
        super(root);
        head = root.getChild("head");
        body = root.getChild("body");
        rightArm = root.getChild("right_arm");
        leftArm = root.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
        orbitA = root.getChild("orbit_a");
        orbitB = root.getChild("orbit_b");
        orbitC = root.getChild("orbit_c");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        root.addOrReplaceChild("head",
                CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        root.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(16, 16).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        root.addOrReplaceChild("right_arm",
                CubeListBuilder.create().texOffs(40, 16).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F),
                PartPose.offset(-5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("left_arm",
                CubeListBuilder.create().texOffs(32, 48).addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F),
                PartPose.offset(5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("right_leg",
                CubeListBuilder.create().texOffs(0, 16).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F),
                PartPose.offset(-1.9F, 12.0F, 0.0F));
        root.addOrReplaceChild("left_leg",
                CubeListBuilder.create().texOffs(16, 48).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F),
                PartPose.offset(1.9F, 12.0F, 0.0F));

        root.addOrReplaceChild("orbit_a",
                CubeListBuilder.create().texOffs(0, 32).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F),
                PartPose.offset(-5.0F, 1.0F, 0.0F));
        root.addOrReplaceChild("orbit_b",
                CubeListBuilder.create().texOffs(8, 32).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F),
                PartPose.offset(0.0F, -1.0F, 0.0F));
        root.addOrReplaceChild("orbit_c",
                CubeListBuilder.create().texOffs(16, 32).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F),
                PartPose.offset(5.0F, 1.0F, 0.0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(StrangerRenderState state) {
        float walk = state.walkAnimationPos;
        float amount = Math.min(1.0F, state.walkAnimationSpeed);
        float age = state.ageInTicks;

        head.xRot = state.xRot * ((float) Math.PI / 180.0F);
        head.yRot = state.yRot * ((float) Math.PI / 180.0F);
        head.zRot = (float) Math.sin(age * 0.075F) * 0.012F;

        body.xRot = 0.0F;
        body.yRot = 0.0F;
        body.zRot = (float) Math.sin(age * 0.075F) * 0.009F;

        rightArm.xRot = (float) Math.cos(walk * 0.6662F + Math.PI) * 2.0F * amount - 0.08F;
        leftArm.xRot = (float) Math.cos(walk * 0.6662F) * 2.0F * amount - 0.08F;
        rightArm.yRot = 0.0F;
        leftArm.yRot = 0.0F;
        rightLeg.xRot = (float) Math.cos(walk * 0.6662F) * 1.4F * amount;
        leftLeg.xRot = (float) Math.cos(walk * 0.6662F + Math.PI) * 1.4F * amount;

        float orbit = age * 0.075F;
        orbitA.yRot = orbit;
        orbitB.yRot = orbit + (float) (Math.PI * 2.0D / 3.0D);
        orbitC.yRot = orbit + (float) (Math.PI * 4.0D / 3.0D);
        orbitA.xRot = 0.18F + (float) Math.sin(orbit) * 0.16F;
        orbitB.xRot = 0.18F + (float) Math.sin(orbit + 2.094F) * 0.16F;
        orbitC.xRot = 0.18F + (float) Math.sin(orbit + 4.188F) * 0.16F;
        float bob = (float) Math.sin(age * 0.09F) * 0.35F;
        orbitA.y = 1.0F + bob;
        orbitB.y = -1.0F - bob * 0.65F;
        orbitC.y = 1.0F + bob * 0.85F;
    }
}
