package com.usuup.arcanevault.client;

import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;

/**
 * Single source of truth for the last node hit-tested by vanilla AdvancementTab.tick.
 * Click handling consumes this exact result instead of rebuilding screen coordinates.
 */
public final class TalentHoverTracker {
    private static AdvancementTab hoveredTab;
    private static AdvancementWidget hoveredWidget;

    private TalentHoverTracker() { }

    public static void capture(AdvancementTab tab, AdvancementWidget widget) {
        hoveredTab = widget == null ? null : tab;
        hoveredWidget = widget;
    }

    public static AdvancementWidget getHovered(AdvancementTab tab) {
        return hoveredTab == tab ? hoveredWidget : null;
    }

    public static void clear() {
        hoveredTab = null;
        hoveredWidget = null;
    }
}
