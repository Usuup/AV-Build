package com.usuup.arcanevault;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
public final class DungeonResetHud {
    private static final Identifier HUD_ID = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon_reset_hud");
    private DungeonResetHud() { }
    public static void register() { HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, HUD_ID, DungeonResetHud::extract); }
    private static void extract(net.minecraft.client.gui.GuiGraphicsExtractor graphics, net.minecraft.client.DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null
                || !minecraft.level.dimension().equals(DungeonDimensions.DUNGEON) || !DungeonResetHudState.isVisible()) return;
        String text = "Dungeon Reset [" + DungeonResetHudState.processedChunks() + "/" + DungeonResetHudState.totalChunks() + " chunks]";
        int x = (graphics.guiWidth() - minecraft.font.width(text)) / 2;
        int y = ArcaneVaultHudLayout.getLungeHudY(graphics.guiHeight());
        graphics.text(minecraft.font, text, x, y, 0xFFFFFFFF, true);
    }
}
