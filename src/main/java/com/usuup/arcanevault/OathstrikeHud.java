package com.usuup.arcanevault;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public final class OathstrikeHud {
    private static final Identifier HUD_ID = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "oathstrike_hud");
    private static final int ACTION_BAR_OFFSET = 82;

    private OathstrikeHud() {
    }

    public static void register() {
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, HUD_ID, OathstrikeHud::extract);
    }

    private static void extract(GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || !OathstrikeHudState.isVisible()
                || OathstrikeEnchantment.getLevel(minecraft.player.getMainHandItem()) < 3) {
            return;
        }

        String text = "Lunge [" + OathstrikeHudState.getCharges() + "/" + OathstrikeHudState.getMaxCharges() + "]"
                + " " + OathstrikeService.formatLungeDuration(OathstrikeHudState.getRefillTicks())
                + " | " + OathstrikeService.formatLungeDuration(OathstrikeHudState.getCooldownTicks());
        int x = (graphics.guiWidth() - minecraft.font.width(text)) / 2;
        int y = graphics.guiHeight() - ACTION_BAR_OFFSET;
        graphics.text(minecraft.font, text, x, y, 0xFFFFFFFF, true);
    }
}
