package com.usuup.arcanevault.mixin.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Captures the hovered node from Paginated Advancements' own tab implementation.
 * This mixin is loaded only when the optional mod is present.
 */
@Mixin(targets = "de.dafuqs.paginatedadvancements.client.PaginatedAdvancementTab", remap = false)
public abstract class PaginatedAdvancementTabWellspringMixin {
    @Shadow(remap = false)
    private AdvancementWidget hoveredWidget;

    @Inject(method = "drawWidgetTooltip", at = @At("TAIL"), remap = false)
    private void arcanevault$rememberHoveredAdvancement(
            GuiGraphicsExtractor context,
            int mouseX,
            int mouseY,
            int startX,
            int startY,
            int endXWindow,
            int endY,
            CallbackInfo ci) {
        PaginatedAdvancementsCompatibility.setHoveredAdvancementId(
                hoveredWidget == null ? null : hoveredWidget.getAdvancement().id());
    }
}
