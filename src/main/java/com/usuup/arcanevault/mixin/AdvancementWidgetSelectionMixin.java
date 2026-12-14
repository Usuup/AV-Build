package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.SelectedTalentNode;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds a high-contrast double outline to the currently selected Wellspring node. */
@Mixin(AdvancementWidget.class)
public abstract class AdvancementWidgetSelectionMixin {
    @Shadow
    public abstract int getX();

    @Shadow
    public abstract int getY();

    @Shadow
    public abstract net.minecraft.advancements.AdvancementHolder getAdvancement();

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void arcanevault$renderSelectedWellspringOutline(
            GuiGraphicsExtractor graphics, int xo, int yo, CallbackInfo ci) {
        Identifier selected = SelectedTalentNode.getSelectedWellspring();
        if (selected == null || !selected.equals(getAdvancement().id())) {
            return;
        }

        int x = xo + getX();
        int y = yo + getY();
        graphics.outline(x - 1, y - 1, 28, 28, 0xFFFFC45C);
        graphics.outline(x, y, 26, 26, 0xFF70400F);
    }
}
