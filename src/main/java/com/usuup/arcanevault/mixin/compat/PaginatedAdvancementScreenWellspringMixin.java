package com.usuup.arcanevault.mixin.compat;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Clears cached hover state whenever the optional Advancement screen is opened. */
@Mixin(targets = "de.dafuqs.paginatedadvancements.client.PaginatedAdvancementScreen", remap = false)
public abstract class PaginatedAdvancementScreenWellspringMixin {
    @Inject(method = "init", at = @At("HEAD"), remap = false)
    private void arcanevault$clearPreviousHover(CallbackInfo ci) {
        PaginatedAdvancementsCompatibility.clearHoveredAdvancement();
    }
}
