package com.usuup.arcanevault.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.usuup.arcanevault.ArcaneVault;
import com.usuup.arcanevault.WellspringUnlockPayload;
import com.usuup.arcanevault.mixin.compat.PaginatedAdvancementsCompatibility;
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

/** Right-click a Wellspring Advancement node directly to request its unlock. */
@Mixin(AdvancementsScreen.class)
public abstract class AdvancementsScreenWellspringMixin {
    private static final int WINDOW_INSIDE_X = 9;
    private static final int WINDOW_INSIDE_Y = 18;

    @Shadow private AdvancementTab selectedTab;
    @Shadow private int leftPos;
    @Shadow private int topPos;

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void arcanevault$unlockHoveredWellspring(
            MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT) {
            return;
        }

        Identifier hoveredAdvancementId = arcanevault$getHoveredAdvancementId(event);
        if (hoveredAdvancementId == null
                || !ArcaneVault.MOD_ID.equals(hoveredAdvancementId.getNamespace())
                || !arcanevault$isWellspringNode(hoveredAdvancementId)) {
            return;
        }

        if (!ClientPlayNetworking.canSend(WellspringUnlockPayload.TYPE)) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.gui != null) {
                minecraft.gui.hud.setOverlayMessage(Component.translatable(
                        "message.arcanevault.wellspring.network_unavailable"), false);
            }
            cir.setReturnValue(true);
            return;
        }

        ClientPlayNetworking.send(new WellspringUnlockPayload(hoveredAdvancementId));
        cir.setReturnValue(true);
    }

    private Identifier arcanevault$getHoveredAdvancementId(MouseButtonEvent event) {
        if (PaginatedAdvancementsCompatibility.isPaginatedAdvancementScreen(this)) {
            return PaginatedAdvancementsCompatibility.getHoveredAdvancementId();
        }
        if (selectedTab == null) {
            return null;
        }

        // Refresh vanilla's hit-test at the exact click coordinates to avoid stale hover state.
        selectedTab.tick(
                (int) event.x() - leftPos - WINDOW_INSIDE_X,
                (int) event.y() - topPos - WINDOW_INSIDE_Y
        );
        AdvancementWidget hovered =
                ((AdvancementTabAccessor) selectedTab).arcanevault$getHovered();
        return hovered == null ? null : hovered.getAdvancement().id();
    }

    private static boolean arcanevault$isWellspringNode(Identifier id) {
        return switch (id.getPath()) {
            case "talent_tree/passive/resource/wellspring_1",
                    "talent_tree/passive/resource/wellspring_2",
                    "talent_tree/passive/resource/wellspring_3" -> true;
            default -> false;
        };
    }
}
