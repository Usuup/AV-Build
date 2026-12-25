package com.usuup.arcanevault;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
public final class HoardholdHud {
    private static final Identifier HUD_ID = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "hoardhold_hud");
    private HoardholdHud() {}
    public static void register() {
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, HUD_ID, HoardholdHud::extract);
    }
    private static void extract(GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) return;
        HoardholdInventoryPayload.Entry entry = HoardholdClientState.find(minecraft.player.getMainHandItem());
        String text = HoardholdDisplayFormatter.formatHud(entry);
        if (!text.isEmpty()) graphics.text(minecraft.font, text,
                HoardholdDisplayFormatter.centeredHudX(graphics.guiWidth(), minecraft.font.width(text)),
                HoardholdDisplayFormatter.lungeAlignedHudY(graphics.guiHeight()), 0xFFFFFFFF, true);
    }
}
