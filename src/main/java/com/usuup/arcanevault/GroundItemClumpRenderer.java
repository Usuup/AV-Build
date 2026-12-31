package com.usuup.arcanevault;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix4f;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Submits a full-bright, camera-facing item label after world geometry. */
public final class GroundItemClumpRenderer {
    private GroundItemClumpRenderer() {}

    public static void register() {
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null || minecraft.player == null) return;

            CameraRenderState camera = context.levelState().cameraRenderState;
            if (camera == null || !camera.initialized) return;

            float partialTick = camera.cameraEntityPartialTicks;
            List<ItemEntity> targets = GroundItemClumpRaycast.findTargets(
                    minecraft.level, minecraft.player, partialTick);
            Vec3 cameraPos = camera.pos;
            for (ItemEntity target : targets) {
                Component label = GroundItemClumpLabelFormatter.format(target);
                if (label == null) continue;

                Vec3 entityPos = target.getPosition(partialTick);
                PoseStack poseStack = context.poseStack();
                poseStack.pushPose();
                poseStack.translate(
                        entityPos.x - cameraPos.x,
                        entityPos.y + target.getBbHeight() + 0.35D - cameraPos.y,
                        entityPos.z - cameraPos.z
                );
                poseStack.mulPose(new Matrix4f().rotation(camera.orientation));
                poseStack.scale(0.025F, -0.025F, 0.025F);

                float halfWidth = minecraft.font.width(label.getVisualOrderText()) * 0.5F;
                var collector = context.submitNodeCollector();
                // Use the see-through text pipeline with an explicit background. The
                // per-item OUTLINE/NONE raycast above remains the authoritative wall gate.
                collector.submitTextBackground(
                        poseStack, -halfWidth - 1.0F, -1.0F, halfWidth + 1.0F, 8.0F,
                        GroundItemClumpLabelFormatter.LABEL_BACKGROUND_ARGB,
                        Font.DisplayMode.SEE_THROUGH, LightCoordsUtil.FULL_BRIGHT);
                collector.submitText(
                        poseStack, -halfWidth, 0.0F, label.getVisualOrderText(), false,
                        Font.DisplayMode.SEE_THROUGH, LightCoordsUtil.FULL_BRIGHT,
                        0xFFFFFFFF, 0, 0);
                poseStack.popPose();
            }
        });
    }
}
