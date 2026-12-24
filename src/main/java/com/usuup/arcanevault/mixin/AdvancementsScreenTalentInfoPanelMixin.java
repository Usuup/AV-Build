package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.client.TalentNodeInfoPanel;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adds the scrollable modifier detail panel without changing Talent progression or mechanics. */
@Mixin(value = AdvancementsScreen.class, priority = 1100)
public abstract class AdvancementsScreenTalentInfoPanelMixin {
    @Shadow private AdvancementTab selectedTab;
    @Shadow private int leftPos;
    @Shadow private int topPos;

    @Inject(method = "extractInside", at = @At("TAIL"))
    private void arcanevault$renderTalentNodeInfoPanel(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        TalentNodeInfoPanel.render(graphics, selectedTab, leftPos, topPos);
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void arcanevault$scrollTalentNodeInfoPanel(
            double mouseX, double mouseY, double scrollX, double scrollY,
            CallbackInfoReturnable<Boolean> cir) {
        if (TalentNodeInfoPanel.handleScroll(mouseX, mouseY, scrollY, selectedTab, leftPos, topPos)) {
            cir.setReturnValue(true);
        }
    }
}
