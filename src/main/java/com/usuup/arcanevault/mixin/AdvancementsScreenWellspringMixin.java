package com.usuup.arcanevault.mixin;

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
import com.mojang.blaze3d.platform.InputConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Right-clicking a Wellspring node requests its server-authoritative unlock. */
@Mixin(AdvancementsScreen.class)
public abstract class AdvancementsScreenWellspringMixin {
    private static final int WINDOW_INSIDE_X = 9;
    private static final int WINDOW_INSIDE_Y = 18;

    @Shadow
    private AdvancementTab selectedTab;

    @Shadow
    private int leftPos;

    @Shadow
    private int topPos;

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void arcanevault$unlockHoveredWellspring(
            MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        // Minecraft 26.3 uses SDL mouse-button values: left is 1 and right is 3.
        // Use the mapped game constant so left-click remains completely owned
        // by vanilla or another Advancement-screen mod.
        if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT) {
            return;
        }

        Identifier hoveredAdvancementId = null;
        if (selectedTab != null) {
            // Vanilla updates this field during its screen tick. Refresh the
            // hit-test at the exact click coordinates to avoid stale hover data.
            selectedTab.tick(
                    (int) event.x() - leftPos - WINDOW_INSIDE_X,
                    (int) event.y() - topPos - WINDOW_INSIDE_Y
            );

            AdvancementWidget hovered =
                    ((AdvancementTabAccessor) selectedTab).arcanevault$getHovered();
            if (hovered != null) {
                hoveredAdvancementId = hovered.getAdvancement().id();
            }
        } else if (PaginatedAdvancementsCompatibility.isPaginatedAdvancementScreen(this)) {
            // Paginated Advancements replaces the vanilla screen with a subclass
            // that owns a different selected-tab field and hovered-widget field.
            hoveredAdvancementId = PaginatedAdvancementsCompatibility.getHoveredAdvancementId();
        }

        if (hoveredAdvancementId == null
                || !ArcaneVault.MOD_ID.equals(hoveredAdvancementId.getNamespace())) {
            return;
        }

        int level = switch (hoveredAdvancementId.getPath()) {
            case "talent_tree/passive/resource/wellspring_1" -> 1;
            case "talent_tree/passive/resource/wellspring_2" -> 2;
            case "talent_tree/passive/resource/wellspring_3" -> 3;
            default -> 0;
        };
        if (level == 0) {
            return;
        }

        if (!ClientPlayNetworking.canSend(WellspringUnlockPayload.TYPE)) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null) {
                minecraft.gui.hud.setOverlayMessage(
                        Component.translatable("message.arcanevault.wellspring.network_unavailable"), false);
            }
            cir.setReturnValue(true);
            return;
        }

        ClientPlayNetworking.send(new WellspringUnlockPayload(level));
        cir.setReturnValue(true);
    }
}
