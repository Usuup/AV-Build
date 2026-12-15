package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.client.AdvancementScreenLayout;
import com.usuup.arcanevault.client.AdvancementZoomState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Implements Ctrl + mouse-wheel zoom, anchored to the cursor position. */
@Mixin(AdvancementsScreen.class)
public abstract class AdvancementsScreenZoomMixin {
    @Shadow
    private AdvancementTab selectedTab;

    @Shadow
    private int leftPos;

    @Shadow
    private int topPos;

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void arcanevault$zoomWithControlWheel(
            double mouseX,
            double mouseY,
            double scrollX,
            double scrollY,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!Minecraft.getInstance().hasControlDown() || scrollY == 0.0 || selectedTab == null) {
            return;
        }

        float oldZoom = AdvancementZoomState.getZoom();
        float newZoom = AdvancementZoomState.step(scrollY > 0.0 ? 1 : -1);
        if (newZoom != oldZoom) {
            int insideWidth = AdvancementScreenLayout.insideWidth();
            int insideHeight = AdvancementScreenLayout.insideHeight();

            // Use the same dynamic inside origin as vanilla's extractTooltips -> tab.tick path.
            double anchorX = mouseX - AdvancementScreenLayout.insideLeft(leftPos);
            double anchorY = mouseY - AdvancementScreenLayout.insideTop(topPos);
            if (anchorX < 0 || anchorX > insideWidth) {
                anchorX = insideWidth / 2.0;
            }
            if (anchorY < 0 || anchorY > insideHeight) {
                anchorY = insideHeight / 2.0;
            }

            AdvancementTabAccessor tab = (AdvancementTabAccessor) selectedTab;
            double nextScrollX = tab.arcanevault$getScrollX()
                    + anchorX * (1.0D / newZoom - 1.0D / oldZoom);
            double nextScrollY = tab.arcanevault$getScrollY()
                    + anchorY * (1.0D / newZoom - 1.0D / oldZoom);

            // If the whole tree fits, re-center it in the new visible canvas.
            // Otherwise preserve the cursor anchor and let vanilla clamping bound the offsets.
            tab.arcanevault$setScrollX(selectedTab.canScrollHorizontally()
                    ? nextScrollX
                    : AdvancementScreenLayout.visibleWidth() / 2.0D
                            - (tab.arcanevault$getMinX() + tab.arcanevault$getMaxX()) / 2.0D);
            tab.arcanevault$setScrollY(selectedTab.canScrollVertically()
                    ? nextScrollY
                    : AdvancementScreenLayout.visibleHeight() / 2.0D
                            - (tab.arcanevault$getMinY() + tab.arcanevault$getMaxY()) / 2.0D);
            // Re-clamp the new offsets against the zoom-adjusted visible canvas.
            selectedTab.scroll(0.0D, 0.0D);
        }

        cir.setReturnValue(true);
    }
}
