package com.usuup.arcanevault;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.Locale;

public final class LeylineHud {
    private static final Identifier HUD_ID = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "leyline_hud");

    private static final int LEFT_MARGIN = 5;
    private static final int BOTTOM_MARGIN = 5;
    private static final float HUD_SCALE = 0.75F;
    // Shared fixed geometry: 16 × 6px segments + 15 × 1px gaps = 111 GUI pixels before scaling.
    private static final int SEGMENT_COUNT = ArcaneVaultHudLayout.BAR_SEGMENT_COUNT;
    private static final int SEGMENT_WIDTH = ArcaneVaultHudLayout.BAR_SEGMENT_WIDTH;
    private static final int SEGMENT_HEIGHT = ArcaneVaultHudLayout.BAR_SEGMENT_HEIGHT;
    private static final int SEGMENT_GAP = ArcaneVaultHudLayout.BAR_SEGMENT_GAP;
    private static final int GAP_ABOVE_LEYLINE = 4;

    private LeylineHud() {
    }

    public static void register() {
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, HUD_ID, LeylineHud::extract);
    }

    public static int getReservedHeight(Minecraft minecraft) {
        int unscaledHeight = minecraft.font.lineHeight + 3
                + SEGMENT_HEIGHT + 2 + GAP_ABOVE_LEYLINE;
        return Math.round(unscaledHeight * HUD_SCALE);
    }

    private static void extract(GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || !LeylineHudState.isVisible()) {
            return;
        }

        int screenHeight = graphics.guiHeight();
        int lineHeight = minecraft.font.lineHeight;
        int textBlockHeight = lineHeight + 3;
        int barHeight = SEGMENT_HEIGHT + 2;
        int totalHeight = textBlockHeight + barHeight;
        int x = LEFT_MARGIN;
        int anchorY = screenHeight - BOTTOM_MARGIN;
        int topY = anchorY - totalHeight;

        String label = String.format(
                Locale.ROOT,
                "Leyline | XP: %d/15 | %,d/%,d",
                LeylineHudState.getRemainder(),
                LeylineHudState.getBank(),
                LeylineHudState.getCapacity()
        );

        // Scale the complete HUD around its bottom-left anchor so it stays
        // aligned to the screen edge while text and bar shrink together.
        graphics.pose().pushMatrix();
        try {
            graphics.pose().translate(
                    LEFT_MARGIN * (1.0F - HUD_SCALE),
                    anchorY * (1.0F - HUD_SCALE)
            );
            graphics.pose().scale(HUD_SCALE, HUD_SCALE);

            // All HUD text is plain white as approved.
            graphics.text(minecraft.font, label, x, topY, 0xFFFFFFFF, true);

            int barY = topY + textBlockHeight;
            int capacity = Math.max(1, LeylineHudState.getCapacity());
            double normalized = Math.max(0.0D,
                    Math.min(1.0D, (double) LeylineHudState.getBank() / capacity));
            double segmentProgress = normalized * SEGMENT_COUNT;

            for (int i = 0; i < SEGMENT_COUNT; i++) {
                int segmentX = x + i * (SEGMENT_WIDTH + SEGMENT_GAP);
                int color = gradient((float) i / (SEGMENT_COUNT - 1));
                int outlineColor = mix(color, 0xFF102D35, 0.62F);
                graphics.outline(segmentX, barY, SEGMENT_WIDTH, SEGMENT_HEIGHT, outlineColor);
                graphics.fill(segmentX + 1, barY + 1,
                        segmentX + SEGMENT_WIDTH - 1, barY + SEGMENT_HEIGHT - 1, 0xFF183B3A);

                double fillAmount = Math.max(0.0D, Math.min(1.0D, segmentProgress - i));
                int innerWidth = (int) Math.round((SEGMENT_WIDTH - 2) * fillAmount);
                if (innerWidth > 0) {
                    graphics.fill(segmentX + 1, barY + 1,
                            segmentX + 1 + innerWidth, barY + SEGMENT_HEIGHT - 1, color);
                }
            }
        } finally {
            graphics.pose().popMatrix();
        }
    }

    private static int gradient(float progress) {
        // Soft spring green -> clear cyan.
        return mix(0xFFA4EF9A, 0xFF39D9EA, progress);
    }

    private static int mix(int from, int to, float amount) {
        float t = Math.max(0.0F, Math.min(1.0F, amount));
        int a = Math.round(((from >>> 24) & 255) * (1.0F - t) + ((to >>> 24) & 255) * t);
        int r = Math.round(((from >>> 16) & 255) * (1.0F - t) + ((to >>> 16) & 255) * t);
        int g = Math.round(((from >>> 8) & 255) * (1.0F - t) + ((to >>> 8) & 255) * t);
        int b = Math.round((from & 255) * (1.0F - t) + (to & 255) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
