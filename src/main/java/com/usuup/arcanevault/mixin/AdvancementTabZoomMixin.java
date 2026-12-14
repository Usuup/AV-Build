package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.client.AdvancementScreenLayout;
import com.usuup.arcanevault.client.AdvancementZoomState;
import com.usuup.arcanevault.client.TalentHoverTracker;
import com.usuup.arcanevault.mixin.AdvancementTabAccessor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps vanilla Advancement rendering, hover, tooltips, and panning in one zoom coordinate space. */
@Mixin(AdvancementTab.class)
public abstract class AdvancementTabZoomMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void arcanevault$captureVanillaHitTest(int mouseX, int mouseY, CallbackInfo ci) {
        AdvancementTab tab = (AdvancementTab) (Object) this;
        TalentHoverTracker.capture(tab, ((AdvancementTabAccessor) tab).arcanevault$getHovered());
    }

    // AdvancementsScreen already subtracts its dynamic inside origin before calling tick.
    // Convert those screen-space deltas to tree-space pixels with the same floor rule as click fallback.
    @ModifyVariable(method = "tick", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int arcanevault$unscaleMouseX(int mouseX) {
        return (int) Math.floor(mouseX / AdvancementZoomState.getZoom());
    }

    @ModifyVariable(method = "tick", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int arcanevault$unscaleMouseY(int mouseY) {
        return (int) Math.floor(mouseY / AdvancementZoomState.getZoom());
    }

    @ModifyConstant(method = "tick", constant = @Constant(intValue = 234))
    private int arcanevault$visibleHoverWidth(int original) {
        return AdvancementScreenLayout.visibleWidth();
    }

    @ModifyConstant(method = "tick", constant = @Constant(intValue = 113))
    private int arcanevault$visibleHoverHeight(int original) {
        return AdvancementScreenLayout.visibleHeight();
    }

    @ModifyConstant(method = "extractContents", constant = @Constant(intValue = 234))
    private int arcanevault$canvasScissorWidth(int original) {
        return AdvancementScreenLayout.insideWidth();
    }

    @ModifyConstant(method = "extractContents", constant = @Constant(intValue = 113))
    private int arcanevault$canvasScissorHeight(int original) {
        return AdvancementScreenLayout.insideHeight();
    }

    @ModifyConstant(method = "extractContents", constant = @Constant(intValue = 117))
    private int arcanevault$centerTreeX(int original) {
        return AdvancementScreenLayout.visibleWidth() / 2;
    }

    @ModifyConstant(method = "extractContents", constant = @Constant(intValue = 56))
    private int arcanevault$centerTreeY(int original) {
        return AdvancementScreenLayout.visibleHeight() / 2;
    }

    @ModifyConstant(method = "extractContents", constant = @Constant(intValue = 15))
    private int arcanevault$backgroundTileCountX(int original) {
        return AdvancementScreenLayout.backgroundTileCountX();
    }

    @ModifyConstant(method = "extractContents", constant = @Constant(intValue = 8))
    private int arcanevault$backgroundTileCountY(int original) {
        return AdvancementScreenLayout.backgroundTileCountY();
    }

    @ModifyConstant(method = "extractTooltips", constant = @Constant(intValue = 234))
    private int arcanevault$tooltipOverlayWidth(int original) {
        return AdvancementScreenLayout.insideWidth();
    }

    @ModifyConstant(method = "extractTooltips", constant = @Constant(intValue = 113))
    private int arcanevault$tooltipOverlayHeight(int original) {
        return AdvancementScreenLayout.insideHeight();
    }

    @ModifyConstant(method = "scroll", constant = @Constant(intValue = 234))
    private int arcanevault$scrollViewportWidth(int original) {
        return AdvancementScreenLayout.visibleWidth();
    }

    @ModifyConstant(method = "scroll", constant = @Constant(intValue = 113))
    private int arcanevault$scrollViewportHeight(int original) {
        return AdvancementScreenLayout.visibleHeight();
    }

    @ModifyConstant(method = "canScrollHorizontally", constant = @Constant(intValue = 234))
    private int arcanevault$horizontalScrollViewport(int original) {
        return AdvancementScreenLayout.visibleWidth();
    }

    @ModifyConstant(method = "canScrollVertically", constant = @Constant(intValue = 113))
    private int arcanevault$verticalScrollViewport(int original) {
        return AdvancementScreenLayout.visibleHeight();
    }

    @ModifyVariable(method = "scroll", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private double arcanevault$scaleScrollDeltaX(double amount) {
        return amount / AdvancementZoomState.getZoom();
    }

    @ModifyVariable(method = "scroll", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private double arcanevault$scaleScrollDeltaY(double amount) {
        return amount / AdvancementZoomState.getZoom();
    }

    @Redirect(
            method = "extractContents",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/advancements/AdvancementWidget;extractConnectivity(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIZ)V",
                    ordinal = 0
            )
    )
    private void arcanevault$scaleFirstConnectivity(
            AdvancementWidget widget, GuiGraphicsExtractor graphics, int xo, int yo, boolean completed) {
        arcanevault$drawScaledConnectivity(widget, graphics, xo, yo, completed);
    }

    @Redirect(
            method = "extractContents",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/advancements/AdvancementWidget;extractConnectivity(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIZ)V",
                    ordinal = 1
            )
    )
    private void arcanevault$scaleSecondConnectivity(
            AdvancementWidget widget, GuiGraphicsExtractor graphics, int xo, int yo, boolean completed) {
        arcanevault$drawScaledConnectivity(widget, graphics, xo, yo, completed);
    }

    @Redirect(
            method = "extractContents",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/advancements/AdvancementWidget;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;II)V"
            )
    )
    private void arcanevault$scaleAdvancementWidgets(
            AdvancementWidget widget, GuiGraphicsExtractor graphics, int xo, int yo) {
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.scale(AdvancementZoomState.getZoom(), AdvancementZoomState.getZoom());
            widget.extractRenderState(graphics, xo, yo);
        } finally {
            pose.popMatrix();
        }
    }

    @Redirect(
            method = "extractTooltips",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/advancements/AdvancementWidget;extractHover(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIFIII)V"
            )
    )
    private void arcanevault$scaleHoveredWidgetAndTooltip(
            AdvancementWidget widget,
            GuiGraphicsExtractor graphics,
            int scrollX,
            int scrollY,
            float fade,
            int screenX,
            int screenY,
            int screenWidth
    ) {
        float zoom = AdvancementZoomState.getZoom();
        int canvasOriginX = screenX + 9;
        int canvasOriginY = screenY + 18;
        int effectiveScreenWidth = canvasOriginX
                + (int) Math.ceil(Math.max(0, screenWidth - canvasOriginX) / (double) zoom);

        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.scale(zoom, zoom);
            widget.extractHover(
                    graphics,
                    scrollX,
                    scrollY,
                    fade,
                    canvasOriginX,
                    canvasOriginY,
                    effectiveScreenWidth
            );
        } finally {
            pose.popMatrix();
        }
    }

    private void arcanevault$drawScaledConnectivity(
            AdvancementWidget widget, GuiGraphicsExtractor graphics, int xo, int yo, boolean completed) {
        Matrix3x2fStack pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.scale(AdvancementZoomState.getZoom(), AdvancementZoomState.getZoom());
            widget.extractConnectivity(graphics, xo, yo, completed);
        } finally {
            pose.popMatrix();
        }
    }
}
