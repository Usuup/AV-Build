package com.usuup.arcanevault.mixin.compat;

import com.usuup.arcanevault.compat.PaginatedAdvancementsCompatibility;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "de.dafuqs.paginatedadvancements.client.PaginatedAdvancementTab", remap = false)
public abstract class PaginatedAdvancementTabWellspringMixin {
    @Shadow(remap = false) private AdvancementWidget hoveredWidget;

    @Inject(method = "drawWidgetTooltip", at = @At("TAIL"), remap = false)
    private void arcanevault$rememberHoveredAdvancement(
            GuiGraphicsExtractor context, int mouseX, int mouseY,
            int startX, int startY, int endXWindow, int endY, CallbackInfo ci) {
        PaginatedAdvancementsCompatibility.setHoveredAdvancementId(
                hoveredWidget == null ? null : hoveredWidget.getAdvancement().id());
    }
}
