package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.ArcaneVault;
import com.usuup.arcanevault.SelectedTalentNode;
import com.usuup.arcanevault.WellspringUnlockPayload;
import com.usuup.arcanevault.WellspringVesselItem;
import com.usuup.arcanevault.WellspringVesselService;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * InventoryScreen inherits mouseClicked from AbstractRecipeBookScreen in
 * Minecraft 26.3. Injecting only AbstractContainerScreen.mouseClicked misses
 * that override, so this handler attaches to the method that actually runs.
 */
@Mixin(AbstractRecipeBookScreen.class)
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
        if (event.button() != 1) {
            return;
        }

        boolean playerInventory = (Object) this instanceof InventoryScreen;
        ArcaneVault.LOGGER.info(
                "[Vessel click] right-click reached screen={} at ({}, {}), playerInventory={}",
                this.getClass().getName(), event.x(), event.y(), playerInventory
        );
        if (!playerInventory) {
            return;
        }

        // getHoveredSlot(x, y) performs the vanilla hit-test using this exact
        // click's coordinates; do not rely on the possibly stale hoveredSlot
        // field last updated during the previous render/extract pass.
        Slot slot = ((InventoryScreenSlotAccessor) this)
                .arcanevault$getHoveredSlot(event.x(), event.y());
        if (slot == null) {
            ArcaneVault.LOGGER.info("[Vessel click] slot=NONE");
            return;
        }

        String itemId = slot.hasItem()
                ? BuiltInRegistries.ITEM.getKey(slot.getItem().getItem()).toString()
                : "minecraft:air";
        boolean vessel = slot.hasItem() && slot.getItem().is(WellspringVesselItem.INSTANCE);
        ArcaneVault.LOGGER.info(
                "[Vessel click] slot={} item={} vessel={}",
                slot.index, itemId, vessel
        );

        if (vessel) {
            arcanevault$handleVesselClick(slot);
            // Consume only the right-click on the Vessel; ordinary inventory
            // clicks and every other item continue through vanilla/mod handlers.
            cir.setReturnValue(true);
        }
    }

    private static void arcanevault$handleVesselClick(Slot slot) {
        Minecraft minecraft = Minecraft.getInstance();
        Identifier selectedNode = SelectedTalentNode.getSelectedWellspring();

        ArcaneVault.LOGGER.info("[Vessel click] Wellspring Vessel recognized; selected={}", selectedNode);

        if (selectedNode == null) {
            arcanevault$actionbar("[ArcaneVault] No Wellspring node selected.");
            return;
        }

        int selectedLevel = switch (selectedNode.getPath()) {
            case "talent_tree/passive/resource/wellspring_1" -> 1;
            case "talent_tree/passive/resource/wellspring_2" -> 2;
            case "talent_tree/passive/resource/wellspring_3" -> 3;
            default -> 0;
        };
        if (selectedLevel == 0) {
            arcanevault$actionbar("[ArcaneVault] No Wellspring node selected.");
            return;
        }

        int vesselLevel = WellspringVesselService.getStoredLevel(slot.getItem());
        int nextLevel = vesselLevel + 1;
        if (selectedLevel > nextLevel) {
            arcanevault$actionbar("[ArcaneVault] Unlock Wellspring " + arcanevault$roman(nextLevel) + " first.");
            return;
        }
        if (selectedLevel < nextLevel) {
            arcanevault$actionbar("[ArcaneVault] Wellspring " + arcanevault$roman(selectedLevel)
                    + " is already unlocked.");
            return;
        }

        int currentXp = WellspringVesselService.getStoredExperience(slot.getItem());
        int requiredXp = WellspringVesselService.requiredExperience(selectedLevel);
        if (currentXp < requiredXp) {
            arcanevault$actionbar("[ArcaneVault] Not enough XP in Vessel (Current: "
                    + currentXp + " / Required: " + requiredXp + " XP).");
            return;
        }

        if (minecraft.player == null || !ClientPlayNetworking.canSend(WellspringUnlockPayload.TYPE)) {
            arcanevault$actionbar("[ArcaneVault] Cannot send Wellspring unlock request (network unavailable).");
            return;
        }

        ClientPlayNetworking.send(new WellspringUnlockPayload(selectedNode.toString()));
        ArcaneVault.LOGGER.info("[Vessel click] sent WellspringUnlockPayload for {}", selectedNode);
        arcanevault$actionbar("[ArcaneVault] Unlocking Wellspring " + arcanevault$roman(selectedLevel) + "...");
    }

    private static void arcanevault$actionbar(String message) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui != null && minecraft.gui.hud != null) {
            minecraft.gui.hud.setOverlayMessage(Component.literal(message), false);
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
