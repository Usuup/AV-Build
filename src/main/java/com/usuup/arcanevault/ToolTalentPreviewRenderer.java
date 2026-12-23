package com.usuup.arcanevault;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;

public final class ToolTalentPreviewRenderer {
    private ToolTalentPreviewRenderer() {}

    public static void register() {
        LevelRenderEvents.BEFORE_GIZMOS.register(context -> {
            if (ToolTalentPreviewClientState.positions().isEmpty()) return;
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null || minecraft.player == null) {
                ToolTalentPreviewClientState.clear();
                return;
            }

            int color = switch (ToolTalentPreviewClientState.mode()) {
                case ToolTalentPreviewPayload.MODE_TIMBER,
                     ToolTalentPreviewPayload.MODE_VEINMINER,
                     ToolTalentPreviewPayload.MODE_HARVESTER -> 0xFFFFFFFF;
                default -> 0;
            };
            if (color == 0) return;

            try (var collection = context.levelRenderer().collectPerFrameRenderThreadGizmos()) {
                GizmoStyle style = GizmoStyle.stroke(color, 2.0F);
                var positions = ToolTalentPreviewClientState.positions();
                int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
                int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
                for (var pos : positions) {
                    if (minecraft.level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) continue;
                    minX = Math.min(minX, pos.getX());
                    minY = Math.min(minY, pos.getY());
                    minZ = Math.min(minZ, pos.getZ());
                    maxX = Math.max(maxX, pos.getX() + 1);
                    maxY = Math.max(maxY, pos.getY() + 1);
                    maxZ = Math.max(maxZ, pos.getZ() + 1);
                }
                if (minX != Integer.MAX_VALUE) {
                    // One connected outer selection volume instead of a wireframe cube per block.
                    Gizmos.cuboid(new AABB(minX, minY, minZ, maxX, maxY, maxZ), 0.002F, style)
                            .setAlwaysOnTop();
                }
            }
        });
    }
}
