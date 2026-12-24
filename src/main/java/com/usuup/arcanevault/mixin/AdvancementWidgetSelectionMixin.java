package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.ArcaneVault;
import com.usuup.arcanevault.TalentNodeTooltipFormatter;
import com.usuup.arcanevault.client.AdvancementScreenLayout;
import com.usuup.arcanevault.client.AdvancementZoomState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.resources.Identifier;
import java.util.Optional;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AdvancementWidget.class)
public abstract class AdvancementWidgetSelectionMixin {
    @ModifyConstant(method = "extractHover", constant = @Constant(intValue = 113))
    private int arcanevault$zoomTooltipVerticalBoundary(int original) {
        return AdvancementScreenLayout.visibleHeight();
    }

    /** Replace vanilla's long title/description tooltip on every ArcaneVault Talent node. */
    @Inject(method = "extractHover", at = @At("TAIL"))
    private void arcanevault$replaceTalentNodeTooltip(
            GuiGraphicsExtractor graphics, int xo, int yo, float fade,
            int screenxo, int screenyo, int screenWidth, CallbackInfo ci) {
        AdvancementWidget widget = (AdvancementWidget) (Object) this;
        Identifier id = widget.getAdvancement().id();
        if (!ArcaneVault.MOD_ID.equals(id.getNamespace())
                || !TalentNodeTooltipFormatter.isTalentNodePath(id.getPath())) return;
        float zoom = AdvancementZoomState.getZoom();
        int tooltipX = screenxo + Math.round((widget.getX() - xo) * zoom) + 24;
        int tooltipY = screenyo + Math.round((widget.getY() - yo) * zoom) + 24;
        graphics.setTooltipForNextFrame(Minecraft.getInstance().font,
                TalentNodeTooltipFormatter.formatCompact(widget.getDisplay().title()),
                Optional.empty(), tooltipX, tooltipY);
    }
}
