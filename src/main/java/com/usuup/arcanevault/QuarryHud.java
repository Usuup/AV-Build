package com.usuup.arcanevault;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

public final class QuarryHud {
    private static final Identifier HUD_ID = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "quarry_hud");

    private static final int LEFT_MARGIN = 5;
    private static final int BOTTOM_MARGIN = 5;
    private static final float HUD_SCALE = 0.75F;
    // Shared fixed geometry: 16 × 6px segments + 15 × 1px gaps = 111 GUI pixels before scaling.
    private static final int SEGMENT_COUNT = ArcaneVaultHudLayout.BAR_SEGMENT_COUNT;
    private static final int SEGMENT_WIDTH = ArcaneVaultHudLayout.BAR_SEGMENT_WIDTH;
    private static final int SEGMENT_HEIGHT = ArcaneVaultHudLayout.BAR_SEGMENT_HEIGHT;
    private static final int SEGMENT_GAP = ArcaneVaultHudLayout.BAR_SEGMENT_GAP;

    private QuarryHud() {
    }

    public static void register() {
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, HUD_ID, QuarryHud::extract);
    }

    private static void extract(GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        // Attached after HOTBAR, so the vanilla HUD visibility condition (including F1) is inherited.
        if (minecraft.player == null || minecraft.level == null) {
            return;
        }

        ItemStack held = minecraft.player.getMainHandItem();
        int level = QuarryEnchantment.getQuarryLevel(held);
        if (level <= 0 || QuarryEnchantment.getEfficiencyLevel(held) <= 0) {
            return;
        }

        int maxStacks = QuarryEnchantment.getMaxStacksForLevel(level);
        int stacks = QuarryEnchantment.getCurrentStacks(held);
        double totalPoints = QuarryEnchantment.getCurrentPoints(held);
        double fractionalPoints = totalPoints - Math.floor(totalPoints);
        double bonus = QuarryEnchantment.getCurrentBonusPercent(held) * 100.0D;
        long remaining = QuarryEnchantment.getDecayRemainingTicks(held, minecraft.level.getGameTime());

        int screenHeight = graphics.guiHeight();
        int lineHeight = minecraft.font.lineHeight;
        int textBlockHeight = lineHeight * 2 + 3;
        int barBlockHeight = SEGMENT_HEIGHT + 2;
        int totalHeight = textBlockHeight + barBlockHeight;
        int x = LEFT_MARGIN;
        int leylineOffset = LeylineHudState.isVisible() ? LeylineHud.getReservedHeight(minecraft) : 0;
        int anchorY = screenHeight - BOTTOM_MARGIN - leylineOffset;
        int topY = anchorY - totalHeight;

        String title = "QUARRY " + roman(level) + "  " + String.format(Locale.ROOT, "+%.1f%%", bonus);
        String timerText = remaining < 0 ? "NO TIMER"
                : remaining == 0 ? "OVERDUE"
                : String.format(Locale.ROOT, "%.1fs", remaining / 20.0D);
        String info = String.format(Locale.ROOT, "STK %d/%d | PT %.2f/1.00 | %s",
                stacks, maxStacks, fractionalPoints, timerText);

        // Scale the complete HUD around the bottom-left anchor. When Leyline
        // is visible, anchor above its reserved scaled height to avoid overlap.
        graphics.pose().pushMatrix();
        try {
            graphics.pose().translate(
                    LEFT_MARGIN * (1.0F - HUD_SCALE),
                    anchorY * (1.0F - HUD_SCALE)
            );
            graphics.pose().scale(HUD_SCALE, HUD_SCALE);

            // Text-only HUD: no panel, background, or surrounding frame.
            graphics.text(minecraft.font, title, x, topY, 0xFFFFFFFF, true);
            graphics.text(minecraft.font, info, x, topY + lineHeight + 2, 0xFFE0E6F0, true);

            // A 16-cell pixel bar summarizes full stacks plus the current fractional point.
            int barY = topY + textBlockHeight + 1;
            double normalizedProgress = Math.max(0.0D,
                    Math.min(1.0D, (stacks + fractionalPoints) / Math.max(1.0D, maxStacks)));
            double segmentProgress = normalizedProgress * SEGMENT_COUNT;

            for (int i = 0; i < SEGMENT_COUNT; i++) {
                int segmentX = x + i * (SEGMENT_WIDTH + SEGMENT_GAP);
                graphics.outline(segmentX, barY, SEGMENT_WIDTH, SEGMENT_HEIGHT, 0xFF727B8C);

                double fillAmount = Math.max(0.0D, Math.min(1.0D, segmentProgress - i));
                int innerWidth = (int) Math.round((SEGMENT_WIDTH - 2) * fillAmount);
                if (innerWidth > 0) {
                    int color = gradient(level, (float) i / (SEGMENT_COUNT - 1));
                    graphics.fill(segmentX + 1, barY + 1,
                            segmentX + 1 + innerWidth, barY + SEGMENT_HEIGHT - 1, color);
                }
            }
        } finally {
            graphics.pose().popMatrix();
        }
    }

    private static String roman(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            default -> Integer.toString(level);
        };
    }

    private static int gradient(int level, float progress) {
        int blue = 0xFF2864FF, cyan = 0xFF20E4FF, red = 0xFFFF4141, purple = 0xFFA34DFF;
        if (level <= 1) return mix(blue, cyan, progress);
        if (level == 2) return progress < 0.5F
                ? mix(blue, cyan, progress * 2.0F)
                : mix(cyan, red, (progress - 0.5F) * 2.0F);
        if (progress < 1.0F / 3.0F) return mix(blue, cyan, progress * 3.0F);
        if (progress < 2.0F / 3.0F) return mix(cyan, red, (progress - 1.0F / 3.0F) * 3.0F);
        return mix(red, purple, (progress - 2.0F / 3.0F) * 3.0F);
    }

    private static int mix(int from, int to, float amount) {
        float t = Math.max(0.0F, Math.min(1.0F, amount));
        int a = Math.round(((from >>> 24) & 255) * (1 - t) + ((to >>> 24) & 255) * t);
        int r = Math.round(((from >>> 16) & 255) * (1 - t) + ((to >>> 16) & 255) * t);
        int g = Math.round(((from >>> 8) & 255) * (1 - t) + ((to >>> 8) & 255) * t);
        int b = Math.round((from & 255) * (1 - t) + (to & 255) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
