package com.usuup.arcanevault.mixin.betteradvancements;

import betteradvancements.common.gui.BetterAdvancementTab;
import betteradvancements.common.gui.BetterAdvancementWidget;
import betteradvancements.common.gui.BetterAdvancementsScreen;
import com.usuup.arcanevault.AlveusUnlockPayload;
import com.usuup.arcanevault.ArcaneVault;
import com.usuup.arcanevault.SelectedTalentNode;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Preserves Talent selection and Alveus activation in Better Advancements. */
@Mixin(value = BetterAdvancementsScreen.class, remap = false)
public abstract class BetterAdvancementsScreenWellspringMixin {
    @Unique private static final int ARCANEVAULT_SIDE = 30;
    @Unique private static final int ARCANEVAULT_TOP = 40;
    @Unique private static final int ARCANEVAULT_PADDING = 9;

    @Inject(
            method = "mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z",
            at = @At("HEAD"),
            cancellable = true,
            remap = false
    )
    private void arcanevault$handleTalentNodeClick(
            MouseButtonEvent event,
            boolean doubleClick,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (event.button() != 0 && event.button() != 1) {
            return;
        }

        BetterAdvancementWidget hovered = arcanevault$getHoveredWidget(event);
        if (hovered == null) {
            return;
        }

        Identifier id = hovered.getAdvancement().holder().id();
        if (!ArcaneVault.MOD_ID.equals(id.getNamespace())
                || !id.getPath().startsWith("talent_tree/")) {
            return;
        }

        if (event.button() == 0) {
            SelectedTalentNode.selectWellspring(id);
            // Treat Talent-node selection as handled instead of forwarding the same
            // click into Better Advancements' and Screen's remaining click handlers.
            cir.setReturnValue(true);
            return;
        }

        if ("talent_tree/skill/utility/alveus".equals(id.getPath())
                && ClientPlayNetworking.canSend(AlveusUnlockPayload.TYPE)) {
            SelectedTalentNode.clear();
            ClientPlayNetworking.send(new AlveusUnlockPayload());
            cir.setReturnValue(true);
        }
    }

    @Unique
    private BetterAdvancementWidget arcanevault$getHoveredWidget(MouseButtonEvent event) {
        BetterAdvancementsScreenAccessor screenAccessor =
                (BetterAdvancementsScreenAccessor) (Object) this;
        BetterAdvancementTab selectedTab = screenAccessor.arcanevault$getSelectedTab();
        if (selectedTab == null) {
            return null;
        }

        Screen screen = (Screen) (Object) this;
        // These offsets and the content insets mirror BetterAdvancementsScreen's
        // renderToolTips() path; do not add a second window offset.
        int left = ARCANEVAULT_SIDE + (screen.width - screenAccessor.arcanevault$getInternalWidth()) / 2;
        int top = ARCANEVAULT_TOP + (screen.height - screenAccessor.arcanevault$getInternalHeight()) / 2;
        double mouseX = event.x() - left - ARCANEVAULT_PADDING;
        double mouseY = event.y() - top - 2 * ARCANEVAULT_PADDING;

        BetterAdvancementTabAccessor tabAccessor =
                (BetterAdvancementTabAccessor) (Object) selectedTab;
        for (BetterAdvancementWidget widget : tabAccessor.arcanevault$getWidgets().values()) {
            if (widget.isMouseOver(
                    tabAccessor.arcanevault$getScrollX(),
                    tabAccessor.arcanevault$getScrollY(),
                    mouseX,
                    mouseY,
                    BetterAdvancementsScreen.zoom
            )) {
                return widget;
            }
        }
        return null;
    }
}
