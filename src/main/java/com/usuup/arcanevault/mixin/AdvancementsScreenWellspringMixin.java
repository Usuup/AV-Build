package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.ArcaneVault;
import com.usuup.arcanevault.WellspringUnlockPayload;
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
        if (event.button() != 1 || selectedTab == null) {
            return;
        }

        // Refresh the tab's hit-test at the exact click coordinates. Vanilla updates
        // this field during its screen tick; doing it here avoids stale/null hover data
        // when a click arrives between the last tick and the next render.
        selectedTab.tick(
                (int) event.x() - leftPos - WINDOW_INSIDE_X,
                (int) event.y() - topPos - WINDOW_INSIDE_Y
        );

        AdvancementWidget hovered =
                ((AdvancementTabAccessor) selectedTab).arcanevault$getHovered();
        if (hovered == null) {
            return;
        }

        Identifier id = hovered.getAdvancement().id();
        if (!ArcaneVault.MOD_ID.equals(id.getNamespace())) {
            return;
        }

        int level = switch (id.getPath()) {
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
                minecraft.player.displayClientMessage(
                        Component.translatable("message.arcanevault.wellspring.network_unavailable"), true);
            }
            cir.setReturnValue(true);
            return;
        }

        ClientPlayNetworking.send(new WellspringUnlockPayload(level));
        cir.setReturnValue(true);
    }
}
