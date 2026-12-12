package com.usuup.arcanevault.compat;

import net.minecraft.resources.Identifier;

/** Client-side bridge for optional Paginated Advancements; intentionally outside the Mixin package. */
public final class PaginatedAdvancementsCompatibility {
    private static final String PAGINATED_SCREEN =
            "de.dafuqs.paginatedadvancements.client.PaginatedAdvancementScreen";
    private static Identifier hoveredAdvancementId;

    private PaginatedAdvancementsCompatibility() {}
    public static void setHoveredAdvancementId(Identifier id) { hoveredAdvancementId = id; }
    public static Identifier getHoveredAdvancementId() { return hoveredAdvancementId; }
    public static void clearHoveredAdvancement() { hoveredAdvancementId = null; }
    public static boolean isPaginatedAdvancementScreen(Object screen) {
        return screen != null && PAGINATED_SCREEN.equals(screen.getClass().getName());
    }
}
