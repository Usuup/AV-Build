package com.usuup.arcanevault.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.usuup.arcanevault.ArcaneVault;
import com.usuup.arcanevault.mixin.compat.PaginatedAdvancementsCompatibility;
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

/** Left-click selects a Talent node; right-clicking the Vessel in Inventory activates it. */
@Mixin(AdvancementsScreen.class)
public abstract class AdvancementsScreenWellspringMixin {
    private static final int WINDOW_INSIDE_X = 9;
    private static final int WINDOW_INSIDE_Y = 18;

    @Shadow private AdvancementTab selectedTab;
    @Shadow private int leftPos;
    @Shadow private int topPos;

    @Inject(method = "mouseClicked", at = @At("HEAD"))
    private void arcanevault$selectTalentNode(
            MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return;

        Identifier hoveredAdvancementId = arcanevault$getHoveredAdvancementId(event);
        if (hoveredAdvancementId == null
                || !ArcaneVault.MOD_ID.equals(hoveredAdvancementId.getNamespace())) return;

        PaginatedAdvancementsCompatibility.setSelectedAdvancementId(hoveredAdvancementId);
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui != null) {
            minecraft.gui.hud.setOverlayMessage(Component.translatable(
                    "message.arcanevault.wellspring.selected", hoveredAdvancementId.getPath()), false);
        }
        // Do not cancel: vanilla/Paginated Advancements still receives the left-click.
    }

    private Identifier arcanevault$getHoveredAdvancementId(MouseButtonEvent event) {
        if (PaginatedAdvancementsCompatibility.isPaginatedAdvancementScreen(this)) {
            return PaginatedAdvancementsCompatibility.getHoveredAdvancementId();
        }
        if (selectedTab == null) return null;
        selectedTab.tick(
                (int) event.x() - leftPos - WINDOW_INSIDE_X,
                (int) event.y() - topPos - WINDOW_INSIDE_Y
        );
        AdvancementWidget hovered = ((AdvancementTabAccessor) selectedTab).arcanevault$getHovered();
        return hovered == null ? null : hovered.getAdvancement().id();
    }
}
