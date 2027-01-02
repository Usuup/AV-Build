package com.usuup.arcanevault;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

public final class TheStrangerClient {
    private TheStrangerClient() {}

    public static void register() {
        ModelLayerRegistry.registerModelLayer(TheStrangerModel.LAYER_LOCATION, TheStrangerModel::createBodyLayer);
        EntityRenderers.register(StrangerBossContent.THE_STRANGER, TheStrangerRenderer::new);
    }

    public static final class TheStrangerModel extends EntityModel<ArmedEntityRenderState> implements ArmedModel {
        public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
                Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "the_stranger"), "main");
        private final ModelPart waist, head, body, rightArm, leftArm, rightLeg, leftLeg, orbit;
        private final float baseOrbitY;

        public TheStrangerModel(ModelPart root) {
            super(root);
            waist = root.getChild("Waist");
            head = waist.getChild("Head");
            body = waist.getChild("Body");
            rightArm = waist.getChild("Right Arm");
            leftArm = waist.getChild("Left Arm");
            rightLeg = root.getChild("Right Leg");
            leftLeg = root.getChild("Left Leg");
            orbit = root.getChild("orbit");
            baseOrbitY = orbit.y;
        }

        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            PartDefinition waist = root.addOrReplaceChild("Waist", CubeListBuilder.create(),
                    PartPose.offset(0.0F, 12.0F, 0.0F));
            waist.addOrReplaceChild("Head", CubeListBuilder.create().texOffs(0, 0)
                    .addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(0)), PartPose.offset(0, -12, 0));
            waist.addOrReplaceChild("Body", CubeListBuilder.create().texOffs(16, 16)
                    .addBox(-4, 0, -2, 8, 12, 4, new CubeDeformation(0)), PartPose.offset(0, -12, 0));
            waist.addOrReplaceChild("Right Arm", CubeListBuilder.create().texOffs(40, 16)
                    .addBox(-3, -2, -2, 4, 12, 4, new CubeDeformation(0)), PartPose.offset(-5, -10, 0));
            waist.addOrReplaceChild("Left Arm", CubeListBuilder.create().texOffs(32, 48)
                    .addBox(-1, -2, -2, 4, 12, 4, new CubeDeformation(0)), PartPose.offset(5, -10, 0));
            root.addOrReplaceChild("Right Leg", CubeListBuilder.create().texOffs(0, 16)
                    .addBox(-2, 0, -2, 4, 12, 4, new CubeDeformation(0)), PartPose.offset(-1.9F, 12, 0));
            root.addOrReplaceChild("Left Leg", CubeListBuilder.create().texOffs(16, 48)
                    .addBox(-2, 0, -2, 4, 12, 4, new CubeDeformation(0)), PartPose.offset(1.9F, 12, 0));
            root.addOrReplaceChild("orbit", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(4, -7, -7, 2, 2, 2, new CubeDeformation(0))
                    .texOffs(0, 0).addBox(-12, -4, -10, 2, 2, 2, new CubeDeformation(0))
                    .texOffs(0, 0).addBox(11, 8, 1, 2, 2, 2, new CubeDeformation(0))
                    .texOffs(0, 0).addBox(6, -1, -7, 2, 2, 2, new CubeDeformation(0))
                    .texOffs(0, 0).addBox(11, -1, 12, 2, 2, 2, new CubeDeformation(0))
                    .texOffs(0, 0).addBox(11, -1, -7, 2, 2, 2, new CubeDeformation(0))
                    .texOffs(0, 0).addBox(-10, -1, 5, 2, 2, 2, new CubeDeformation(0))
                    .texOffs(0, 0).addBox(13, 7, -8, 2, 2, 2, new CubeDeformation(0))
                    .texOffs(0, 0).addBox(-12, 14, -1, 2, 2, 2, new CubeDeformation(0)),
                    PartPose.offset(0, 0, 0));
            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public void setupAnim(ArmedEntityRenderState state) {
            super.setupAnim(state);
            head.yRot = state.yRot * Mth.DEG_TO_RAD;
            head.xRot = state.xRot * Mth.DEG_TO_RAD;
            float walk = state.walkAnimationPos;
            float speed = state.walkAnimationSpeed;
            rightArm.xRot = Mth.cos(walk * 0.6662F + Mth.PI) * 2.0F * speed * 0.5F;
            leftArm.xRot = Mth.cos(walk * 0.6662F) * 2.0F * speed * 0.5F;
            rightLeg.xRot = Mth.cos(walk * 0.6662F) * 1.4F * speed;
            leftLeg.xRot = Mth.cos(walk * 0.6662F + Mth.PI) * 1.4F * speed;
            float t = state.ageInTicks;
            orbit.yRot = t * 0.05F;
            orbit.y = baseOrbitY + Mth.sin(t * 0.1F) * 1.2F;
            orbit.zRot = Mth.sin(t * 0.05F) * 0.12F;
        }

        @Override
        public void translateToHand(EntityRenderState state, HumanoidArm arm, PoseStack poseStack) {
            waist.translateAndRotate(poseStack);
            (arm == HumanoidArm.RIGHT ? rightArm : leftArm).translateAndRotate(poseStack);
        }
    }

    public static final class TheStrangerRenderer
            extends MobRenderer<StrangerEntity, ArmedEntityRenderState, TheStrangerModel> {
        private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(
                ArcaneVault.MOD_ID, "textures/entity/the_stranger.png");

        public TheStrangerRenderer(EntityRendererProvider.Context context) {
            super(context, new TheStrangerModel(context.bakeLayer(TheStrangerModel.LAYER_LOCATION)), 0.5F);
            addLayer(new ItemInHandLayer<>(this));
        }

        @Override
        public ArmedEntityRenderState createRenderState() { return new ArmedEntityRenderState(); }

        @Override
        public void extractRenderState(StrangerEntity entity, ArmedEntityRenderState state, float partialTick) {
            super.extractRenderState(entity, state, partialTick);
            ArmedEntityRenderState.extractArmedEntityRenderState(entity, state, this.itemModelResolver, partialTick);
        }

        @Override
        public Identifier getTextureLocation(ArmedEntityRenderState state) { return TEXTURE; }
    }
}
