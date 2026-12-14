package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.AlveusUnlockPayload;
import com.usuup.arcanevault.ArcaneVault;
import com.usuup.arcanevault.SelectedTalentNode;
import com.usuup.arcanevault.client.AdvancementScreenLayout;
import com.usuup.arcanevault.client.AdvancementZoomState;
import com.usuup.arcanevault.client.TalentHoverTracker;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Left-click selects a Wellspring node. Wellspring unlock is requested by
 * right-clicking the Vessel in inventory. Alveus retains direct right-click activation.
 */
@Mixin(AdvancementsScreen.class)
public abstract class AdvancementsScreenWellspringMixin {
    @Shadow
    private AdvancementTab selectedTab;

    @Shadow
    private int leftPos;

    @Shadow
    private int topPos;

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void arcanevault$handleTalentNodeClick(
            MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (selectedTab == null || (event.button() != 0 && event.button() != 1)) {
            return;
        }

        AdvancementTabAccessor tab = (AdvancementTabAccessor) selectedTab;

        // Prefer vanilla's completed hit-test, but recover synchronously when a click
        // arrives before the next render/tick has refreshed TalentHoverTracker.
        AdvancementWidget hovered = TalentHoverTracker.getHovered(selectedTab);
        if (hovered == null) {
            hovered = arcanevault$findWidgetAtClick(event, tab);
        }

        if (hovered == null) {
            if (event.button() == 0 && arcanevault$isInsideCanvas(event)) {
                Minecraft minecraft = Minecraft.getInstance();
                if (minecraft.player != null) {
                    minecraft.gui.hud.setOverlayMessage(
                            Component.literal("Talent: no node under cursor"),
                            false
                    );
                }
            }
            return;
        }

        Identifier id = hovered.getAdvancement().id();
        if (!ArcaneVault.MOD_ID.equals(id.getNamespace())
                || !id.getPath().startsWith("talent_tree/")) {
            return;
        }

        if (event.button() == 0) {
            SelectedTalentNode.selectWellspring(id);
            Identifier selected = SelectedTalentNode.getSelectedWellspring();
            if (id.equals(selected)) {
                String level = switch (id.getPath()) {
                    case "talent_tree/passive/resource/wellspring_1" -> "I";
                    case "talent_tree/passive/resource/wellspring_2" -> "II";
                    case "talent_tree/passive/resource/wellspring_3" -> "III";
                    default -> "";
                };
                if (!level.isEmpty() && Minecraft.getInstance().player != null) {
                    Minecraft.getInstance().gui.hud.setOverlayMessage(
                            Component.literal(
                                    "Selected: Wellspring " + level
                                            + " — Right-click Wellspring Vessel in inventory to unlock"
                            ),
                            false
                    );
                }
                // Selection is a completed action; do not let the same click start a drag.
                cir.setReturnValue(true);
            }
            return;
        }

        if ("talent_tree/skill/utility/alveus".equals(id.getPath())
                && ClientPlayNetworking.canSend(AlveusUnlockPayload.TYPE)) {
            SelectedTalentNode.clear();
            ClientPlayNetworking.send(new AlveusUnlockPayload());
            cir.setReturnValue(true);
        }
    }

    private AdvancementWidget arcanevault$findWidgetAtClick(
            MouseButtonEvent event, AdvancementTabAccessor tab) {
        double zoom = AdvancementZoomState.getZoom();
        double canvasX = event.x() - AdvancementScreenLayout.insideLeft(leftPos);
        double canvasY = event.y() - AdvancementScreenLayout.insideTop(topPos);

        // Reject clicks outside the actual screen-space canvas before unscaling.
        if (canvasX < 0.0D || canvasY < 0.0D
                || canvasX >= AdvancementScreenLayout.insideWidth()
                || canvasY >= AdvancementScreenLayout.insideHeight()) {
            return null;
        }

        int treeMouseX = (int) Math.floor(canvasX / zoom);
        int treeMouseY = (int) Math.floor(canvasY / zoom);
        int scrollX = (int) tab.arcanevault$getScrollX();
        int scrollY = (int) tab.arcanevault$getScrollY();

        for (AdvancementWidget widget : tab.arcanevault$getWidgets().values()) {
            if (widget.isMouseOver(scrollX, scrollY, treeMouseX, treeMouseY)) {
                return widget;
            }
        }
        return null;
    }

    private boolean arcanevault$isInsideCanvas(MouseButtonEvent event) {
        double canvasX = event.x() - AdvancementScreenLayout.insideLeft(leftPos);
        double canvasY = event.y() - AdvancementScreenLayout.insideTop(topPos);
        return canvasX >= 0.0D && canvasY >= 0.0D
                && canvasX < AdvancementScreenLayout.insideWidth()
                && canvasY < AdvancementScreenLayout.insideHeight();
    }
}
