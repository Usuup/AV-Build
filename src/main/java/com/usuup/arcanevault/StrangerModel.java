package com.usuup.arcanevault;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;

/** Adds restrained phase-specific motion on top of the humanoid walk/attack animation. */
public final class StrangerModel extends HumanoidModel<StrangerRenderState> {
    public StrangerModel(ModelPart root) {
        super(root);
    }

    @Override
    public void setupAnim(StrangerRenderState state) {
        super.setupAnim(state);

        float idle = (float) Math.sin(state.ageInTicks * 0.075F);
        head.zRot += idle * 0.012F;
        body.zRot += idle * 0.009F;

        switch (state.phase) {
            case REFLECTION -> {
                rightArm.xRot -= 0.06F;
                leftArm.xRot -= 0.06F;
            }
            case ADAPTATION -> {
                rightArm.xRot -= 0.16F;
                leftArm.xRot -= 0.10F;
                body.xRot += 0.025F;
            }
            case TRUE_STRANGER -> {
                rightArm.xRot -= 0.28F;
                leftArm.xRot -= 0.22F;
                body.xRot += 0.055F;
                head.xRot -= 0.025F;
            }
        }

        if (state.holdingCrossbow) {
            rightArm.xRot = state.chargingCrossbow ? -1.55F : -1.25F;
            leftArm.xRot = state.chargingCrossbow ? -1.55F : -1.25F;
            rightArm.yRot = -0.22F;
            leftArm.yRot = 0.22F;
        } else if (state.holdingBow) {
            rightArm.xRot = -1.12F;
            leftArm.xRot = -1.12F;
        }
    }
}
