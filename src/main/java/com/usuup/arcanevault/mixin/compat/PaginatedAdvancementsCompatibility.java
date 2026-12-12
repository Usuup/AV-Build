package com.usuup.arcanevault.mixin.compat;

import net.minecraft.resources.Identifier;

/**
 * Client-only bridge for the optional Paginated Advancements screen.
 * The bridge deliberately has no hard references to that optional mod.
 */
public final class PaginatedAdvancementsCompatibility {
    private static final String PAGINATED_SCREEN =
            "de.dafuqs.paginatedadvancements.client.PaginatedAdvancementScreen";

    private static Identifier hoveredAdvancementId;
    private static Identifier selectedAdvancementId;

    private PaginatedAdvancementsCompatibility() {
    }

    public static void setHoveredAdvancementId(Identifier advancementId) {
        hoveredAdvancementId = advancementId;
    }

    public static Identifier getHoveredAdvancementId() {
        return hoveredAdvancementId;
    }

    public static void clearHoveredAdvancement() {
        hoveredAdvancementId = null;
    }

    public static void setSelectedAdvancementId(Identifier advancementId) {
        selectedAdvancementId = advancementId;
    }

    public static Identifier getSelectedAdvancementId() {
        return selectedAdvancementId;
    }

    public static void clearSelectedAdvancement() {
        selectedAdvancementId = null;
    }

    public static boolean isPaginatedAdvancementScreen(Object screen) {
        return screen != null && PAGINATED_SCREEN.equals(screen.getClass().getName());
    }
}
