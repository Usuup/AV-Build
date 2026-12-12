package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.AlveusUnlockPayload;
import com.usuup.arcanevault.ArcaneVault;
import com.usuup.arcanevault.WellspringUnlockPayload;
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

/** Right-clicking a Talent node requests its server-authoritative unlock. */
@Mixin(AdvancementsScreen.class)
public abstract class AdvancementsScreenWellspringMixin {
    @Shadow
    private AdvancementTab selectedTab;

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void arcanevault$unlockHoveredWellspring(
            MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (event.button() != 1 || selectedTab == null) {
            return;
        }

        AdvancementWidget hovered =
                ((AdvancementTabAccessor) selectedTab).arcanevault$getHovered();
        if (hovered == null) {
            return;
        }

        Identifier id = hovered.getAdvancement().id();
        if (!ArcaneVault.MOD_ID.equals(id.getNamespace())) {
            return;
        }

        if ("talent_tree/skill/utility/alveus".equals(id.getPath())) {
            if (ClientPlayNetworking.canSend(AlveusUnlockPayload.TYPE)) {
                ClientPlayNetworking.send(new AlveusUnlockPayload());
                cir.setReturnValue(true);
            }
            return;
        }

        int level = switch (id.getPath()) {
            case "talent_tree/passive/resource/wellspring_1" -> 1;
            case "talent_tree/passive/resource/wellspring_2" -> 2;
            case "talent_tree/passive/resource/wellspring_3" -> 3;
            default -> 0;
        };
        if (level == 0 || !ClientPlayNetworking.canSend(WellspringUnlockPayload.TYPE)) {
            return;
        }

        ClientPlayNetworking.send(new WellspringUnlockPayload(level));
        cir.setReturnValue(true);
    }
}
