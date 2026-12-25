package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.ArcaneVault;
import com.usuup.arcanevault.TalentNodeTooltipFormatter;
import com.usuup.arcanevault.client.AdvancementScreenLayout;
import com.usuup.arcanevault.client.AdvancementZoomState;
import com.usuup.arcanevault.client.TalentInterfaceScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.resources.Identifier;
import java.util.List;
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

    /** Talent names live in the persistent detail panel on the dedicated screen. */
    @Inject(method = "extractHover", at = @At("HEAD"), cancellable = true)
    private void arcanevault$renderCompactTalentNodeLabel(
            GuiGraphicsExtractor graphics, int xo, int yo, float fade,
            int screenxo, int screenyo, int screenWidth, CallbackInfo ci) {
        AdvancementWidget widget = (AdvancementWidget) (Object) this;
        Identifier id = widget.getAdvancement().id();
        if (!ArcaneVault.MOD_ID.equals(id.getNamespace())
                || !TalentNodeTooltipFormatter.isTalentNodePath(id.getPath())) return;

        if (TalentInterfaceScreen.isActive()) {
            ci.cancel();
            return;
        }

        float zoom = AdvancementZoomState.getZoom();
        int labelX = Math.round(screenxo / zoom + widget.getX() - xo + 26.0F / zoom);
        int labelY = Math.round(screenyo / zoom + widget.getY() - yo + 5.0F / zoom);
        int availableWidth = Math.max(24, Math.round((screenWidth - screenxo - 8) / zoom));
        List<FormattedCharSequence> lines = Minecraft.getInstance().font.split(
                widget.getDisplay().title(), Math.min(160, availableWidth));
        if (!lines.isEmpty()) {
            graphics.text(Minecraft.getInstance().font, lines.get(0), labelX, labelY, 0xFFFFD36A, true);
        }
        ci.cancel();
    }
}
