package com.usuup.arcanevault.client;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.multiplayer.ClientAdvancements;

/**
 * Dedicated entry point for ArcaneVault Talent navigation.
 *
 * It deliberately reuses the vanilla Advancement screen implementation:
 * tabs, node widgets, advancement progress, and server-authoritative unlocks
 * remain owned by Minecraft and ArcaneVault's existing networking handlers.
 */
public final class TalentInterfaceScreen extends AdvancementsScreen {
    private static boolean active;

    public TalentInterfaceScreen(ClientAdvancements advancements, Screen lastScreen) {
        super(advancements, lastScreen);
        active = true;
        TalentNodeInfoPanel.clearSelection();
        TalentNodeInfoPanel.setOpen(true);
    }

    public static boolean isActive() {
        return active;
    }

    @Override
    public void removed() {
        super.removed();
        active = false;
        TalentNodeInfoPanel.setOpen(false);
        TalentNodeInfoPanel.clearSelection();
        TalentHoverTracker.clear();
    }
}
