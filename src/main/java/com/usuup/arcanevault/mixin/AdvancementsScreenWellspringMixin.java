package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.AlveusUnlockPayload;
import com.usuup.arcanevault.ArcaneVault;
import com.usuup.arcanevault.SelectedTalentNode;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Left-click selects a Wellspring node. Alveus retains its direct right-click
 * activation; Wellspring unlock is requested by right-clicking the Vessel in inventory.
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

        AdvancementWidget hovered =
                ((AdvancementTabAccessor) selectedTab).arcanevault$getHovered();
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
