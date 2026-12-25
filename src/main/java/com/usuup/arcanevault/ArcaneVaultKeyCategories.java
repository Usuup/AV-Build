package com.usuup.arcanevault;

import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/**
 * Owns the single registration point for every ArcaneVault key-mapping category.
 *
 * Minecraft 26.3 rejects registering the same category identifier more than once,
 * so input modules must reuse these shared instances instead of registering locally.
 */
public final class ArcaneVaultKeyCategories {
    public static final KeyMapping.Category UTILITY = register("utility");
    public static final KeyMapping.Category TALENTS = register("talents");
    public static final KeyMapping.Category BROADWORK = register("broadwork");
    public static final KeyMapping.Category OATHSTRIKE = register("oathstrike");
    public static final KeyMapping.Category SMART_MINE_SELECTOR = register("smart_mine_selector");

    private ArcaneVaultKeyCategories() {
    }

    private static KeyMapping.Category register(String path) {
        return KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, path));
    }
}
