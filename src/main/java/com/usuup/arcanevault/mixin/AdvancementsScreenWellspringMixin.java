package com.usuup.arcanevault.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.usuup.arcanevault.ArcaneVault;
import com.usuup.arcanevault.WellspringUnlockPayload;
import com.usuup.arcanevault.compat.PaginatedAdvancementsCompatibility;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Direct-right-click unlock for Wellspring nodes; left-click stays vanilla navigation. */
@Mixin(AdvancementsScreen.class)
public abstract class AdvancementsScreenWellspringMixin {
    @Shadow private AdvancementTab selectedTab;
    @Shadow private int leftPos;
    @Shadow private int topPos;
    @Shadow @Final private static int WINDOW_INSIDE_X;
    @Shadow @Final private static int WINDOW_INSIDE_Y;

    @Inject(method = "mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z",
            at = @At("HEAD"), cancellable = true)
    private void arcanevault$unlockWellspringOnRightClick(
            MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        ArcaneVault.LOGGER.info(
                "[Wellspring input] AdvancementsScreen.mouseClicked button={} x={} y={}",
                event.button(), event.x(), event.y());

        Identifier hoveredId = arcanevault$getAdvancementAt(event);
        if (hoveredId == null || !ArcaneVault.MOD_ID.equals(hoveredId.getNamespace())
                || !arcanevault$isWellspringNode(hoveredId)) {
            return;
        }

        ArcaneVault.LOGGER.info("[Wellspring input] Hit Talent node {} with button={}",
                hoveredId, event.button());

        if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT) {
            return; // left-click is never consumed and never unlocks
        }

        if (!ClientPlayNetworking.canSend(WellspringUnlockPayload.TYPE)) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.gui != null) {
                minecraft.gui.hud.setOverlayMessage(Component.translatable(
                        "message.arcanevault.wellspring.network_unavailable"), false);
            }
            ArcaneVault.LOGGER.warn("[Wellspring input] Cannot send unlock payload: server does not advertise {}",
                    WellspringUnlockPayload.TYPE.id());
            cir.setReturnValue(true);
            return;
        }

        ClientPlayNetworking.send(new WellspringUnlockPayload(hoveredId));
        ArcaneVault.LOGGER.info("[Wellspring input] Sent unlock payload for {}", hoveredId);
        cir.setReturnValue(true);
    }

    private Identifier arcanevault$getAdvancementAt(MouseButtonEvent event) {
        if (PaginatedAdvancementsCompatibility.isPaginatedAdvancementScreen(this)) {
            return PaginatedAdvancementsCompatibility.getHoveredAdvancementId();
        }
        if (selectedTab == null) return null;

        // Vanilla AdvancementTab.tick applies the active tab's scrollX/scrollY and
        // tests its 26x26 AdvancementWidget bounds using coordinates relative to the page.
        selectedTab.tick((int) event.x() - leftPos - WINDOW_INSIDE_X,
                (int) event.y() - topPos - WINDOW_INSIDE_Y);
        AdvancementWidget hovered = ((AdvancementTabAccessor) selectedTab).arcanevault$getHovered();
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
