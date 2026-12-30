package com.usuup.arcanevault;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Cached Named Loot-style Dungeon labels; entity queries and occlusion raycasts run off the render frame. */
public final class DungeonMobNameplateRenderer {
    // A101: keep entity queries and visibility raycasts bounded to client ticks, not render frames.
    private static final int REFRESH_INTERVAL_TICKS = 4;
    private static final int MAX_VISIBLE_NAMEPLATES = 12;
    private static final double MAX_NAMEPLATE_RANGE = 48.0D;
    private static ClientLevel cachedLevel;
    private static UUID cachedPlayer;
    private static int ticksUntilRefresh;
    private static List<Mob> visibleTargets = List.of();

    private DungeonMobNameplateRenderer() { }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(DungeonMobNameplateRenderer::refreshTargets);
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null || minecraft.player == null || visibleTargets.isEmpty()) return;
            var camera = context.levelState().cameraRenderState;
            if (camera == null || !camera.initialized) return;
            Vec3 cameraPos = camera.pos;
            float partialTick = camera.cameraEntityPartialTicks;
            for (Mob target : visibleTargets) {
                if (target == null || target.isRemoved() || !target.isAlive()
                        || target.level() != minecraft.level) continue;
                var label = target.getCustomName();
                if (label == null) continue;
                Vec3 entityPos = target.getPosition(partialTick);
                PoseStack poseStack = context.poseStack();
                poseStack.pushPose();
                poseStack.translate(entityPos.x - cameraPos.x,
                        entityPos.y + target.getBbHeight() + 0.60D - cameraPos.y,
                        entityPos.z - cameraPos.z);
                poseStack.mulPose(new Matrix4f().rotation(camera.orientation));
                poseStack.scale(0.025F, -0.025F, 0.025F);
                float halfWidth = minecraft.font.width(label.getVisualOrderText()) * 0.5F;
                var collector = context.submitNodeCollector();
                collector.submitTextBackground(poseStack, -halfWidth - 1.0F, -1.0F, halfWidth + 1.0F, 8.0F,
                        0x50000000, Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT);
                collector.submitText(poseStack, -halfWidth, 0.0F, label.getVisualOrderText(), false,
                        Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT, 0xFFFFFFFF, 0, 0);

                var stats = DungeonMobService.formatNameplateStats(target);
                float statsHalfWidth = minecraft.font.width(stats.getVisualOrderText()) * 0.5F;
                collector.submitTextBackground(poseStack, -statsHalfWidth - 1.0F, 9.0F,
                        statsHalfWidth + 1.0F, 18.0F, 0x50000000,
                        Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT);
                collector.submitText(poseStack, -statsHalfWidth, 10.0F, stats.getVisualOrderText(), false,
                        Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT, 0xFFFFFFFF, 0, 0);
                poseStack.popPose();
            }
        });
    }

    private static void refreshTargets(Minecraft minecraft) {
        if (minecraft.level == null || minecraft.player == null
                || !minecraft.level.dimension().equals(DungeonDimensions.DUNGEON)) {
            clearTargets();
            return;
        }
        UUID playerId = minecraft.player.getUUID();
        if (cachedLevel != minecraft.level || !playerId.equals(cachedPlayer)) {
            cachedLevel = minecraft.level;
            cachedPlayer = playerId;
            ticksUntilRefresh = 0;
        }
        if (++ticksUntilRefresh < REFRESH_INTERVAL_TICKS) return;
        ticksUntilRefresh = 0;
        List<Mob> candidates = minecraft.level.getEntitiesOfClass(
                Mob.class, minecraft.player.getBoundingBox().inflate(MAX_NAMEPLATE_RANGE),
                DungeonMobNameplateRenderer::hasDungeonNameplate);
        candidates.sort(Comparator.comparingDouble(minecraft.player::distanceToSqr));
        List<Mob> visible = new ArrayList<>(Math.min(MAX_VISIBLE_NAMEPLATES, candidates.size()));
        for (Mob target : candidates) {
            if (visible.size() >= MAX_VISIBLE_NAMEPLATES) break;
            if (DungeonMobService.canViewerSeeNameplate(minecraft.player, target)) visible.add(target);
        }
        visibleTargets = List.copyOf(visible);
    }

    private static void clearTargets() {
        cachedLevel = null;
        cachedPlayer = null;
        ticksUntilRefresh = 0;
        visibleTargets = List.of();
    }

    public static boolean hasDungeonNameplate(Mob mob) {
        if (mob == null || mob.isRemoved() || !mob.isAlive() || mob.getCustomName() == null
                || !mob.level().dimension().equals(DungeonDimensions.DUNGEON)) return false;
        String label = mob.getCustomName().getString();
        return label.contains(" | Common | Level ") || label.contains(" | Uncommon | Level ")
                || label.contains(" | Rare | Level ") || label.contains(" | Epic | Level ")
                || label.contains(" | Legendary | Level ") || label.contains(" | Mythic | Level ");
    }
}
