package com.usuup.arcanevault;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Stable resource key for ArcaneVault's dedicated Dungeon dimension.
 * The dimension is supplied by the always-enabled built-in dimensions pack.
 */
public final class DungeonDimensions {
    public static final ResourceKey<Level> DUNGEON = ResourceKey.create(
            Registries.DIMENSION,
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon")
    );

    private DungeonDimensions() {
    }
}
