package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.ArcaneVault;
import com.usuup.arcanevault.SelectedTalentNode;
import com.usuup.arcanevault.WellspringUnlockPayload;
import com.usuup.arcanevault.WellspringVesselItem;
import com.usuup.arcanevault.WellspringVesselService;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Handles the Wellspring Vessel before vanilla or inventory-screen helpers can
 * turn a right-click into an ordinary item pickup/swap.
 */
@Mixin(AbstractContainerScreen.class)
public abstract class WellspringVesselInventoryClickMixin {
    @Inject(
            method = "mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private void arcanevault$handleVesselBeforeInventoryClick(
            MouseButtonEvent event,
            boolean doubleClick,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!((Object) this instanceof InventoryScreen) || event.button() != 1) {
            return;
        }

        Slot slot = ((InventoryScreenSlotAccessor) this)
                .arcanevault$getHoveredSlot(event.x(), event.y());
        if (slot != null && slot.hasItem()
                && slot.getItem().is(WellspringVesselItem.INSTANCE)
                && arcanevault$handleVesselClick(slot)) {
            // Consume only the right-click on the Vessel; all other inventory
            // clicks continue through vanilla and other inventory mods.
            cir.setReturnValue(true);
        }
    }

    private static boolean arcanevault$handleVesselClick(Slot slot) {
        Minecraft minecraft = Minecraft.getInstance();
        Identifier selectedNode = SelectedTalentNode.getSelectedWellspring();

        ArcaneVault.LOGGER.info("[Wellspring Vessel] Inventory right-click detected; selected={}", selectedNode);

        if (selectedNode == null) {
            arcanevault$chat("[ArcaneVault] No Wellspring node selected.");
            return true;
        }

        int selectedLevel = switch (selectedNode.getPath()) {
            case "talent_tree/passive/resource/wellspring_1" -> 1;
            case "talent_tree/passive/resource/wellspring_2" -> 2;
            case "talent_tree/passive/resource/wellspring_3" -> 3;
            default -> 0;
        };
        if (selectedLevel == 0) {
            arcanevault$chat("[ArcaneVault] No Wellspring node selected.");
            return true;
        }

        int vesselLevel = WellspringVesselService.getStoredLevel(slot.getItem());
        int nextLevel = vesselLevel + 1;
        if (selectedLevel > nextLevel) {
            arcanevault$chat("[ArcaneVault] Unlock Wellspring " + arcanevault$roman(nextLevel) + " first.");
            return true;
        }
        if (selectedLevel < nextLevel) {
            arcanevault$chat("[ArcaneVault] Wellspring " + arcanevault$roman(selectedLevel)
                    + " is already unlocked.");
            return true;
        }

        int currentXp = WellspringVesselService.getStoredExperience(slot.getItem());
        int requiredXp = WellspringVesselService.requiredExperience(selectedLevel);
        if (currentXp < requiredXp) {
            arcanevault$chat("[ArcaneVault] Not enough XP in Vessel (Current: "
                    + currentXp + " / Required: " + requiredXp + " XP).");
            return true;
        }

        if (minecraft.player == null || !ClientPlayNetworking.canSend(WellspringUnlockPayload.TYPE)) {
            arcanevault$chat("[ArcaneVault] Cannot send Wellspring unlock request (network unavailable).");
            return true;
        }

        ClientPlayNetworking.send(new WellspringUnlockPayload(selectedNode.toString()));
        arcanevault$chat("[ArcaneVault] Unlocking Wellspring " + arcanevault$roman(selectedLevel) + "...");
        return true;
    }

    private static void arcanevault$chat(String message) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui != null) {
            minecraft.gui.hud.getChat().addClientSystemMessage(Component.literal(message));
        }
    }

    private static String arcanevault$roman(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            default -> "?";
        };
    }
}
