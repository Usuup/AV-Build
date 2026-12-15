package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.client.AdvancementScreenLayout;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Keeps the Advancement hover tooltip boundary aligned with the dynamic zoomed canvas. */
@Mixin(AdvancementWidget.class)
public abstract class AdvancementWidgetSelectionMixin {
    @ModifyConstant(method = "extractHover", constant = @Constant(intValue = 113))
    private int arcanevault$zoomTooltipVerticalBoundary(int original) {
        return AdvancementScreenLayout.visibleHeight();
    }
}
