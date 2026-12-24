package com.usuup.arcanevault.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.usuup.arcanevault.client.TalentNodeInfoPanel;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adds the persistent, scrollable Talent node detail panel without changing progression mechanics. */
@Mixin(value = AdvancementsScreen.class, priority = 1100)
public abstract class AdvancementsScreenTalentInfoPanelMixin {
    @Shadow private AdvancementTab selectedTab;
    @Shadow private int leftPos;
    @Shadow private int topPos;

    @Inject(method = "extractInside", at = @At("TAIL"))
    private void arcanevault$renderTalentNodeInfoPanel(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        TalentNodeInfoPanel.render(graphics, selectedTab, leftPos, topPos);
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void arcanevault$toggleTalentInfoPanel(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (event.key() == InputConstants.KEY_LSHIFT
                && TalentNodeInfoPanel.handleLeftShiftPressed(selectedTab, leftPos, topPos)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "keyReleased", at = @At("HEAD"))
    private void arcanevault$releaseTalentInfoPanelToggle(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (event.key() == InputConstants.KEY_LSHIFT) TalentNodeInfoPanel.handleLeftShiftReleased();
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void arcanevault$scrollTalentNodeInfoPanel(
            double mouseX, double mouseY, double scrollX, double scrollY,
            CallbackInfoReturnable<Boolean> cir) {
        if (TalentNodeInfoPanel.handleScroll(mouseX, mouseY, scrollY, selectedTab, leftPos, topPos)) {
            cir.setReturnValue(true);
            return;
        }
        if (TalentNodeInfoPanel.handleHorizontalTreeScroll(mouseX, mouseY, scrollX, scrollY,
                net.minecraft.client.Minecraft.getInstance().hasShiftDown(),
                net.minecraft.client.Minecraft.getInstance().hasControlDown(),
                selectedTab, leftPos, topPos)) {
            cir.setReturnValue(true);
        }
    }
}
