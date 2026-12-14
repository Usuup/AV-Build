package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.AlveusUnlockPayload;
import com.usuup.arcanevault.ArcaneVault;
import com.usuup.arcanevault.SelectedTalentNode;
import com.usuup.arcanevault.client.TalentHoverTracker;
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

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void arcanevault$handleTalentNodeClick(
            MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (selectedTab == null || (event.button() != 0 && event.button() != 1)) {
            return;
        }

        // Consume the exact hit-test result produced by AdvancementTab.tick this frame.
        // Do not recalculate mouse coordinates or use an independently-derived hitbox here.
        AdvancementWidget hovered = TalentHoverTracker.getHovered(selectedTab);
        if (hovered == null) {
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
}
