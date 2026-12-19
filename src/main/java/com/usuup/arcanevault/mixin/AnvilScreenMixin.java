package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.OathboundService;
import com.usuup.arcanevault.OathkeeperFinalForgingService;
import com.usuup.arcanevault.OathkeepersSigilItem;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AnvilMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Replaces only the vanilla "Too Expensive!" label for a valid First Forging preview.
 * The normal Anvil label and rendering path remain untouched for every other transaction.
 */
@Mixin(AnvilScreen.class)
public abstract class AnvilScreenMixin {
    @Shadow @Final private static Component TOO_EXPENSIVE_TEXT;

    @Redirect(
            method = "extractLabels",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/gui/screens/inventory/AnvilScreen;TOO_EXPENSIVE_TEXT:Lnet/minecraft/network/chat/Component;"
            )
    )
    private Component arcanevault$showFirstForgingLevelCost() {
        AnvilMenu menu = ((AnvilScreen) (Object) this).getMenu();
        if (menu.getCost() == OathboundService.FIRST_FORGING_XP_COST
                && OathboundService.isMarkedHeirloom(menu.getSlot(1).getItem())) {
            return Component.literal(Integer.toString(OathboundService.FIRST_FORGING_XP_COST));
        }
        if (menu.getCost() == OathkeeperFinalForgingService.FINAL_FORGING_XP_COST
                && OathkeepersSigilItem.isBoundSigil(menu.getSlot(1).getItem())) {
            return Component.literal(Integer.toString(OathkeeperFinalForgingService.FINAL_FORGING_XP_COST));
        }
        return TOO_EXPENSIVE_TEXT;
    }
}
