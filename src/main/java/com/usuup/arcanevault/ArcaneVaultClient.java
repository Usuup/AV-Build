package com.usuup.arcanevault;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

public final class ArcaneVaultClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> { OathstrikeHudState.clear(); SamsaraClientState.clear(); });
        com.usuup.arcanevault.client.TalentScreenMouseEvents.register();
        LeylineClientNetworking.register();
        LeylineClientInput.register();
        OathstrikeClientInput.register();
        OathstrikeClientNetworking.register();
        OathstrikeHud.register();
        LeylineHud.register();
        QuarryHud.register();
        ItemTooltipCallback.EVENT.register((stack, context, tooltipType, lines) -> {
            if (stack.isEmpty()) {
                return;
            }

            WellspringVesselService.appendTooltip(stack, lines);
            appendQuarryTooltip(stack, lines);
            appendSamsaraTooltip(stack, lines);

        });
    }

    private static void appendSamsaraTooltip(ItemStack stack, java.util.List<Component> lines) {
        if (OathstrikeEnchantment.getLevel(stack) < 5) return;

        lines.add(Component.translatable("tooltip.arcanevault.oathstrike.samsara.title")
                .withStyle(ChatFormatting.DARK_PURPLE));
        if (!SamsaraClientState.isAvailable()) {
            lines.add(Component.translatable("tooltip.arcanevault.oathstrike.samsara.sync")
                    .withStyle(ChatFormatting.DARK_GRAY));
            return;
        }

        int karma = SamsaraClientState.getKarma();
        int filled = Math.max(0, Math.min(10, (int) Math.round(karma / 100.0D * 10.0D)));
        net.minecraft.network.chat.MutableComponent bar = Component.empty();
        for (int i = 0; i < 10; i++) {
            bar.append(Component.literal(i < filled ? "█" : "·").withStyle(
                    i < filled ? ChatFormatting.DARK_GREEN : ChatFormatting.DARK_GRAY));
        }
        lines.add(Component.translatable("tooltip.arcanevault.oathstrike.samsara.karma", bar, karma)
                .withStyle(ChatFormatting.GOLD));

        int cooldown = SamsaraClientState.getCooldownTicks();
        if (cooldown > 0) {
            lines.add(Component.translatable("tooltip.arcanevault.oathstrike.samsara.cooldown",
                    OathstrikeService.formatSamsaraDuration(cooldown)).withStyle(ChatFormatting.YELLOW));
        } else {
            lines.add(Component.translatable("tooltip.arcanevault.oathstrike.samsara.cooldown_ready")
                    .withStyle(ChatFormatting.GREEN));
        }

        if (SamsaraClientState.isReady()) {
            lines.add(Component.translatable("tooltip.arcanevault.oathstrike.samsara.ready")
                    .withStyle(ChatFormatting.GREEN));
        } else if (karma >= OathstrikeService.SAMSARA_MAX_KARMA && cooldown > 0) {
            lines.add(Component.translatable("tooltip.arcanevault.oathstrike.samsara.waiting")
                    .withStyle(ChatFormatting.YELLOW));
        } else {
            lines.add(Component.translatable("tooltip.arcanevault.oathstrike.samsara.charging")
                    .withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("tooltip.arcanevault.oathstrike.samsara.gain")
                .withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("tooltip.arcanevault.oathstrike.samsara.orb_gain")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    private static void appendQuarryTooltip(ItemStack stack, java.util.List<Component> lines) {
        int quarryLevel = QuarryEnchantment.getQuarryLevel(stack);
        if (quarryLevel <= 0) return;

        if (QuarryEnchantment.getEfficiencyLevel(stack) <= 0) {
            lines.add(Component.literal("Quarry inactive: requires Efficiency on this item")
                    .withStyle(ChatFormatting.RED));
            return;
        }

        int maxStacks = QuarryEnchantment.getMaxStacksForLevel(quarryLevel);
        int stacks = QuarryEnchantment.getCurrentStacks(stack);
        double points = QuarryEnchantment.getCurrentPoints(stack);
        double bonusPercent = QuarryEnchantment.getCurrentBonusPercent(stack) * 100.0D;
        int filled = maxStacks <= 0 ? 0 : (int) Math.round(points / maxStacks * 12.0D);
        filled = Math.max(0, Math.min(12, filled));

        net.minecraft.network.chat.MutableComponent bar = Component.empty();
        for (int i = 0; i < 12; i++) {
            if (i < filled) {
                int rgb = quarryGradientColor(quarryLevel, i / 11.0F);
                bar.append(Component.literal("█").withStyle(
                        style -> style.withColor(net.minecraft.network.chat.TextColor.fromRgb(rgb))));
            } else {
                bar.append(Component.literal("·").withStyle(
                        style -> style.withColor(net.minecraft.network.chat.TextColor.fromRgb(0x555555))));
            }
        }

        lines.add(Component.literal("Quarry progress: ").withStyle(ChatFormatting.GRAY)
                .append(bar)
                .append(Component.literal("  " + stacks + "/" + maxStacks).withStyle(ChatFormatting.GRAY)));
        lines.add(Component.literal(String.format(Locale.ROOT, "Efficiency bonus: +%.1f%%", bonusPercent))
                .withStyle(ChatFormatting.AQUA));

        double fractionalPoint = QuarryEnchantment.getFractionalPointProgress(stack);
        lines.add(Component.literal(String.format(Locale.ROOT, "Point: %.2f/1.00", fractionalPoint))
                .withStyle(ChatFormatting.GOLD));

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            lines.add(Component.literal("Next stack decay: unavailable outside a world")
                    .withStyle(ChatFormatting.DARK_GRAY));
        } else {
            long remainingTicks = QuarryEnchantment.getDecayRemainingTicks(stack, minecraft.level.getGameTime());
            if (remainingTicks < 0L) {
                lines.add(Component.literal("Next stack decay: timer data missing")
                        .withStyle(ChatFormatting.RED));
            } else if (remainingTicks == 0L) {
                lines.add(Component.literal("Next stack decay: OVERDUE (server has not applied it)")
                        .withStyle(ChatFormatting.RED));
            } else {
                double remainingSeconds = remainingTicks / 20.0D;
                lines.add(Component.literal(String.format(Locale.ROOT, "Next stack decay: %.1fs", remainingSeconds))
                        .withStyle(ChatFormatting.YELLOW));
            }
        }
    }

    private static int quarryGradientColor(int level, float progress) {
        int blue = 0x2864FF, cyan = 0x20E4FF, red = 0xFF4141, purple = 0xA34DFF;
        if (level <= 1) return interpolateColor(blue, cyan, progress);
        if (level == 2) {
            return progress < 0.5F
                    ? interpolateColor(blue, cyan, progress * 2.0F)
                    : interpolateColor(cyan, red, (progress - 0.5F) * 2.0F);
        }
        if (progress < 1.0F / 3.0F) return interpolateColor(blue, cyan, progress * 3.0F);
        if (progress < 2.0F / 3.0F) {
            return interpolateColor(cyan, red, (progress - 1.0F / 3.0F) * 3.0F);
        }
        return interpolateColor(red, purple, (progress - 2.0F / 3.0F) * 3.0F);
    }

    private static int interpolateColor(int from, int to, float progress) {
        float t = Math.max(0.0F, Math.min(1.0F, progress));
        int r = Math.round(((from >> 16) & 0xFF) * (1.0F - t) + ((to >> 16) & 0xFF) * t);
        int g = Math.round(((from >> 8) & 0xFF) * (1.0F - t) + ((to >> 8) & 0xFF) * t);
        int b = Math.round((from & 0xFF) * (1.0F - t) + (to & 0xFF) * t);
        return (r << 16) | (g << 8) | b;
    }
}
