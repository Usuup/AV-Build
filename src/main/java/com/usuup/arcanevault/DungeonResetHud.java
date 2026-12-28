package com.usuup.arcanevault;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
public final class DungeonResetHud {
    private static final Identifier HUD_ID = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon_hud");
    private DungeonResetHud() { }
    public static void register() { HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, HUD_ID, DungeonResetHud::extract); }
    private static void extract(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.client.DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !mc.level.dimension().equals(DungeonDimensions.DUNGEON)
                || !DungeonResetHudState.isVisible()) return;
        int x = 8, y = 8;
        g.text(mc.font, "UnboundDungeon", x, y, 0xFF7FCB9B, true); y += 11;
        String status = DungeonResetHudState.isChecking()
                ? "Status: Checking " + (int)Math.ceil(DungeonResetHudState.checkingTicksRemaining()/20.0D) + "s"
                : DungeonResetHudState.isResetting()
                ? "Status: Cleanup " + DungeonResetHudState.processedChunks() + "/" + DungeonResetHudState.totalChunks() + " chunks"
                : "Status: Exploring";
        g.text(mc.font, status, x, y, 0xFFFFFFFF, true); y += 10;
        g.text(mc.font, "Depth: " + DungeonResetHudState.depth(), x, y, 0xFFFFFFFF, true); y += 10;
        g.text(mc.font, "Depth Points: " + DungeonResetHudState.points() + "/" + DungeonResetHudState.requiredPoints(), x, y, 0xFFFFFFFF, true); y += 10;
        g.text(mc.font, "Exploration Distance: " + DungeonResetHudState.exploredBlocks() + "/" + DungeonResetHudState.requiredBlocks() + " Blocks", x, y, 0xFFFFFFFF, true);
    }
}
