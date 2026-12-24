package com.usuup.arcanevault;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Submits a camera-facing vanilla-style label for the currently ray-targeted clump. */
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
                // submitNameTag supplies the normal translucent nametag background; its
                // see-through flag remains false so opaque world geometry can occlude it.
                context.submitNodeCollector().submitNameTag(
                        poseStack, Vec3.ZERO, 0, label, false,
                        GroundItemClumpLabelFormatter.FULL_BRIGHT, camera);
                poseStack.popPose();
            }
        });
    }
}
