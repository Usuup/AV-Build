package com.usuup.arcanevault.mixin.betteradvancements;

import betteradvancements.common.gui.BetterAdvancementTab;
import betteradvancements.common.gui.BetterAdvancementWidget;
import betteradvancements.common.gui.BetterAdvancementsScreen;
import com.usuup.arcanevault.AlveusUnlockPayload;
import com.usuup.arcanevault.ArcaneVault;
import com.usuup.arcanevault.WellspringUnlockPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Restores ArcaneVault's right-click Talent unlock interaction on Better Advancements. */
@Mixin(value = BetterAdvancementsScreen.class, remap = false)
public abstract class BetterAdvancementsScreenWellspringMixin {
    private static final int SIDE = 30;
    private static final int TOP = 40;
    private static final int PADDING = 9;

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true, remap = false)
    private void arcanevault$unlockHoveredTalent(
            MouseButtonEvent event,
            boolean doubleClick,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (event.button() != 1) {
            return;
        }

        BetterAdvancementsScreenAccessor screenAccessor =
                (BetterAdvancementsScreenAccessor) (Object) this;
        BetterAdvancementTab selectedTab = screenAccessor.arcanevault$getSelectedTab();
        if (selectedTab == null) {
            return;
        }

        Screen screen = (Screen) (Object) this;
        int internalWidth = screenAccessor.arcanevault$getInternalWidth();
        int internalHeight = screenAccessor.arcanevault$getInternalHeight();
        int left = SIDE + (screen.width - internalWidth) / 2;
        int top = TOP + (screen.height - internalHeight) / 2;

        // Match BetterAdvancementsScreen.renderToolTips() coordinate translation exactly.
        double mouseX = event.x() - left - PADDING;
        double mouseY = event.y() - top - 2 * PADDING;

        BetterAdvancementTabAccessor tabAccessor =
                (BetterAdvancementTabAccessor) (Object) selectedTab;
        for (BetterAdvancementWidget widget : tabAccessor.arcanevault$getWidgets().values()) {
            if (!widget.isMouseOver(
                    tabAccessor.arcanevault$getScrollX(),
                    tabAccessor.arcanevault$getScrollY(),
                    mouseX,
                    mouseY,
                    BetterAdvancementsScreen.zoom
            )) {
                continue;
            }

            Identifier id = widget.getAdvancement().holder().id();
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
            if (level > 0 && ClientPlayNetworking.canSend(WellspringUnlockPayload.TYPE)) {
                ClientPlayNetworking.send(new WellspringUnlockPayload(level));
                cir.setReturnValue(true);
            }
            return;
        }
    }
}
