package com.usuup.arcanevault;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.Button;
import com.usuup.arcanevault.client.AdvancementScreenLayout;
import com.usuup.arcanevault.client.TalentInterfaceScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.MenuScreens;
import com.usuup.arcanevault.client.TalentNodeInfoPanel;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

public final class ArcaneVaultClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof AdvancementsScreen && !(screen instanceof TalentInterfaceScreen)) {
                ScreenKeyboardEvents.afterKeyRelease(screen).register((releasedScreen, event) -> {
                    if (event.key() == InputConstants.KEY_LSHIFT) {
                        TalentNodeInfoPanel.handleLeftShiftReleased();
                    }
                });

                // Keep the entry point outside the expanded Advancement canvas,
                // centered beneath its vanilla-style frame.
                int buttonWidth = 80;
                int buttonHeight = 20;
                int buttonX = (scaledWidth - buttonWidth) / 2;
                int frameBottom = (scaledHeight + AdvancementScreenLayout.windowHeight(scaledHeight)) / 2;
                int buttonY = Math.min(frameBottom + 2, scaledHeight - buttonHeight - 2);

                Screens.getWidgets(screen).add(Button.builder(
                        Component.translatable("gui.arcanevault.talents"),
                        button -> {
                            var connection = client.getConnection();
                            if (connection != null) {
                                client.setScreenAndShow(new TalentInterfaceScreen(connection.getAdvancements(), screen));
                            }
                        }
                ).bounds(buttonX, buttonY, buttonWidth, buttonHeight).build());
            }
        });
        RiftvaultClientNetworking.register();
        RiftvaultClientInput.register();
        MenuScreens.register(RiftvaultMenu.TYPE, RiftvaultScreen::new);
        GroundItemClumpClientNetworking.register();
        GroundItemClumpRenderer.register();
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> { OathstrikeHudState.clear(); OathvolleyHudState.clear(); SamsaraClientState.clear(); OathboundQuestClientState.clear(); OathstrikeQuestClientState.clear(); ToolTalentPreviewClientState.clear(); SmartMineSelectorClientState.clear(); BroadworkClientState.clear(); UtilityTalentProgressClientState.clear(); RiftvaultClientState.clear(); });
        com.usuup.arcanevault.client.TalentScreenMouseEvents.register();
        LeylineClientNetworking.register();
        LeylineClientInput.register();
        OathstrikeClientInput.register();
        OathstrikeClientNetworking.register();
        GlowcapClientNetworking.register();
        GlowcapClientInput.register();
        EcholocatorClientNetworking.register();
        OathvolleyClientNetworking.register();
        OathvolleyClientInput.register();
        ToolTalentPreviewClientNetworking.register();
        SmartMineSelectorClientNetworking.register();
        SmartMineSelectorClientInput.register();
        BroadworkClientNetworking.register();
        UtilityTalentProgressClientNetworking.register();
        BroadworkClientInput.register();
        ToolTalentPreviewRenderer.register();
        OathboundQuestClientNetworking.register();
        OathstrikeHud.register();
        OathvolleyHud.register();
        LeylineHud.register();
        QuarryHud.register();
        EcholocatorHud.register();
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            GlowcapClientState.clear();
            EcholocatorClientState.clear();
        });
        ItemTooltipCallback.EVENT.register((stack, context, tooltipType, lines) -> {
            if (stack.isEmpty()) {
                return;
            }

            WellspringVesselService.appendTooltip(stack, lines);
            appendQuarryTooltip(stack, lines);
            appendSamsaraTooltip(stack, lines);
            appendOathboundQuestTooltip(stack, lines);
            appendOathstrikeTooltip(stack, lines);
            removeDuplicateOathstrikeTooltipLines(stack, lines);

        });
    }


    static void removeDuplicateOathstrikeTooltipLines(ItemStack stack, java.util.List<Component> lines) {
        if (OathstrikeEnchantment.getLevel(stack) <= 0 || lines == null || lines.size() < 2) return;
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < lines.size();) {
            String plain = lines.get(i).getString();
            if (plain.matches("Oathstrike (I|II|III|IV|V|[0-9]+)")) {
                lines.remove(i);
            } else if (!plain.isBlank() && !seen.add(plain)) {
                lines.remove(i);
            } else {
                i++;
            }
        }
    }

    private static void appendOathstrikeTooltip(ItemStack stack, java.util.List<Component> lines) {
        if (OathstrikeEnchantment.getLevel(stack) <= 0) return;
        lines.add(Component.literal("Oathstrike Mastery").withStyle(ChatFormatting.GOLD));
        if (!OathstrikeQuestClientState.isAvailable()) {
            lines.add(Component.literal("Progress: waiting for server sync").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        lines.add(Component.literal("Parry: " + OathstrikeQuestClientState.parries() + "/50 | Counter: " + OathstrikeQuestClientState.counterKills() + "/20").withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal("Strike: " + OathstrikeQuestClientState.strikeKills() + "/250 kills").withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal("Lunge: " + (int) OathstrikeQuestClientState.lungeDistance() + "/1000 blocks").withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal("Whirlwind: " + OathstrikeQuestClientState.whirlwindKills() + "/200 kills").withStyle(ChatFormatting.GRAY));
    }

    private static void appendOathboundQuestTooltip(ItemStack stack, java.util.List<Component> lines) {
        java.util.UUID weaponId = OathboundService.getWeaponUuid(stack);
        if (weaponId == null) return;
        OathboundQuestClientState.Progress p = OathboundQuestClientState.get(weaponId);
        if (p != null && p.questListHidden()) return;
        lines.add(Component.translatable("tooltip.arcanevault.oathbound.quests.title").withStyle(ChatFormatting.GOLD));
        if (p == null) {
            lines.add(Component.translatable("tooltip.arcanevault.oathbound.quests.sync").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        lines.add(Component.translatable("tooltip.arcanevault.oathbound.quests.defender", p.defenderOfTheRealm()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.arcanevault.oathbound.quests.slayer", p.slayersDuty()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.arcanevault.oathbound.quests.shield", p.shieldOfTheRealm()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.arcanevault.oathbound.quests.guardian", p.guardianOfTheVillage()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.arcanevault.oathbound.quests.cure", p.aCureForThePlague()).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(p.isComplete() ? "tooltip.arcanevault.oathbound.quests.complete"
                : "tooltip.arcanevault.oathbound.quests.locked").withStyle(p.isComplete() ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
    }

    private static void appendSamsaraTooltip(ItemStack stack, java.util.List<Component> lines) {
        if (OathstrikeEnchantment.getLevel(stack) < 5) return;
        lines.add(Component.translatable("tooltip.arcanevault.oathstrike.samsara.title").withStyle(ChatFormatting.GOLD));
        lines.add(Component.literal(SamsaraClientState.formatStackLabel()).withStyle(ChatFormatting.GOLD));
        if (SamsaraClientState.isAvailable()) {
            int cooldownTicks = SamsaraClientState.getCooldownTicks();
            if (cooldownTicks > 0) {
                lines.add(Component.translatable("tooltip.arcanevault.oathstrike.samsara.cooldown",
                        OathstrikeService.formatSamsaraDuration(cooldownTicks)).withStyle(ChatFormatting.YELLOW));
            } else {
                lines.add(Component.translatable("tooltip.arcanevault.oathstrike.samsara.cooldown_ready").withStyle(ChatFormatting.GREEN));
            }
        }
        ChatFormatting statusColor = !SamsaraClientState.isAvailable() ? ChatFormatting.DARK_GRAY
                : SamsaraClientState.isReady() ? ChatFormatting.GREEN
                : SamsaraClientState.getKarma() >= OathstrikeService.SAMSARA_MAX_KARMA ? ChatFormatting.YELLOW : ChatFormatting.AQUA;
        lines.add(Component.translatable(SamsaraClientState.getTooltipStatusKey()).withStyle(statusColor));
        lines.add(Component.translatable("tooltip.arcanevault.oathstrike.samsara.gain").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.arcanevault.oathstrike.samsara.orb_gain").withStyle(ChatFormatting.DARK_GRAY));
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
