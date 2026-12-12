package com.usuup.arcanevault.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.usuup.arcanevault.WellspringUnlockPayload;
import com.usuup.arcanevault.WellspringVesselItem;
import com.usuup.arcanevault.mixin.compat.PaginatedAdvancementsCompatibility;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Right-clicking the Wellspring Vessel in the player Inventory activates the selected Talent node. */
@Mixin(AbstractContainerScreen.class)
public abstract class InventoryScreenWellspringMixin {
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void arcanevault$activateSelectedTalent(
            MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof InventoryScreen)
                || event.button() != InputConstants.MOUSE_BUTTON_RIGHT) {
            return;
        }

        Slot hoveredSlot = ((AbstractContainerScreenAccessor) this).arcanevault$getHoveredSlot();
        if (hoveredSlot == null || !hoveredSlot.hasItem()
                || !hoveredSlot.getItem().is(WellspringVesselItem.INSTANCE)) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        var selectedAdvancementId = PaginatedAdvancementsCompatibility.getSelectedAdvancementId();
        if (selectedAdvancementId == null) {
            if (minecraft.gui != null) {
                minecraft.gui.hud.setOverlayMessage(
                        Component.translatable("message.arcanevault.wellspring.select_first"), false);
            }
            cir.setReturnValue(true);
            return;
        }

        if (!ClientPlayNetworking.canSend(WellspringUnlockPayload.TYPE)) {
            if (minecraft.gui != null) {
                minecraft.gui.hud.setOverlayMessage(
                        Component.translatable("message.arcanevault.wellspring.network_unavailable"), false);
            }
            cir.setReturnValue(true);
            return;
        }

        ClientPlayNetworking.send(new WellspringUnlockPayload(selectedAdvancementId));
        cir.setReturnValue(true);
    }
}
