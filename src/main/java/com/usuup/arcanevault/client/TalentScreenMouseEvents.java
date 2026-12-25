package com.usuup.arcanevault.client;

/**
 * Legacy registration entry point retained for source compatibility.
 * Talent navigation is now handled exclusively by TalentClientInput and its
 * standalone Screen; the vanilla Advancement screen receives no Talent widgets.
 */
@Deprecated
public final class TalentScreenMouseEvents {
    private TalentScreenMouseEvents() {
    }

    public static void register() {
        // Intentionally empty.
    }
}
