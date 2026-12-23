package com.usuup.arcanevault;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;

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
                case ToolTalentPreviewPayload.MODE_TIMBER -> 0xFF63D471;
                case ToolTalentPreviewPayload.MODE_VEINMINER -> 0xFF55DDF2;
                case ToolTalentPreviewPayload.MODE_HARVESTER -> 0xFFFFD166;
                default -> 0;
            };
            if (color == 0) return;

            try (var collection = context.levelRenderer().collectPerFrameRenderThreadGizmos()) {
                GizmoStyle style = GizmoStyle.stroke(color, 2.0F);
                for (var pos : ToolTalentPreviewClientState.positions()) {
                    if (minecraft.level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) {
                        continue;
                    }
                    Gizmos.cuboid(pos, 0.002F, style).setAlwaysOnTop();
                }
            }
        });
    }
}
