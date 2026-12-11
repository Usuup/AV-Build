package com.usuup.arcanevault.mixin;

import net.minecraft.world.inventory.AnvilMenu;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Common-side AnvilMenu integration point.
 *
 * Transaction rules currently live in CustomAnvilTransaction; menu injections
 * are intentionally not declared until the exact 26.3 AnvilMenu take/preview
 * path has been verified.
 */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin {
}
