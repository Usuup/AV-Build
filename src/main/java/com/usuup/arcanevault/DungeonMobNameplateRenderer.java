package com.usuup.arcanevault;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.List;

/** Named Loot-style floating labels for Dungeon mobs, gated by a direct block-outline raycast. */
public final class DungeonMobNameplateRenderer {
    private DungeonMobNameplateRenderer() { }

    public static void register() {
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null || minecraft.player == null) return;
            var camera = context.levelState().cameraRenderState;
            if (camera == null || !camera.initialized) return;

            List<Mob> targets = minecraft.level.getEntitiesOfClass(
                    Mob.class, minecraft.player.getBoundingBox().inflate(64.0D),
                    DungeonMobNameplateRenderer::hasDungeonNameplate);
            Vec3 cameraPos = camera.pos;
            float partialTick = camera.cameraEntityPartialTicks;
            for (Mob target : targets) {
                if (!DungeonMobService.canViewerSeeNameplate(minecraft.player, target)) continue;
                var label = target.getCustomName();
                if (label == null) continue;
                Vec3 entityPos = target.getPosition(partialTick);
                PoseStack poseStack = context.poseStack();
                poseStack.pushPose();
                poseStack.translate(entityPos.x - cameraPos.x,
                        entityPos.y + target.getBbHeight() + 0.35D - cameraPos.y,
                        entityPos.z - cameraPos.z);
                poseStack.mulPose(new Matrix4f().rotation(camera.orientation));
                poseStack.scale(0.025F, -0.025F, 0.025F);
                float halfWidth = minecraft.font.width(label.getVisualOrderText()) * 0.5F;
                var collector = context.submitNodeCollector();
                collector.submitTextBackground(poseStack, -halfWidth - 1.0F, -1.0F, halfWidth + 1.0F, 8.0F,
                        0x50000000, Font.DisplayMode.SEE_THROUGH, LightCoordsUtil.FULL_BRIGHT);
                collector.submitText(poseStack, -halfWidth, 0.0F, label.getVisualOrderText(), false,
                        Font.DisplayMode.SEE_THROUGH, LightCoordsUtil.FULL_BRIGHT, 0xFFFFFFFF, 0, 0);
                poseStack.popPose();
            }
        });
    }

    private static boolean hasDungeonNameplate(Mob mob) {
        if (mob == null || mob.isRemoved() || !mob.isAlive() || mob.getCustomName() == null) return false;
        String label = mob.getCustomName().getString();
        return label.contains(" | Common | Level ") || label.contains(" | Uncommon | Level ")
                || label.contains(" | Rare | Level ") || label.contains(" | Epic | Level ")
                || label.contains(" | Legendary | Level ") || label.contains(" | Mythic | Level ");
    }
}
