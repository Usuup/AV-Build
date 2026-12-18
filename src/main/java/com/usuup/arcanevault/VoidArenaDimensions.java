package com.usuup.arcanevault;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Stable resource keys for ArcaneVault's data-driven dimensions.
 *
 * The dimension itself is registered by
 * data/arcanevault/dimension/void_arena.json.
 */
public final class VoidArenaDimensions {
    public static final ResourceKey<Level> VOID_ARENA = ResourceKey.create(
            Registries.DIMENSION,
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "void_arena")
    );

    private VoidArenaDimensions() {
    }
}
