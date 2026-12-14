package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.SelectedTalentNode;
import com.usuup.arcanevault.WellspringUnlockPayload;
import com.usuup.arcanevault.WellspringVesselItem;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Right-clicking the Wellspring Vessel in the player inventory activates the selected Wellspring node. */
@Mixin(AbstractContainerScreen.class)
public abstract class WellspringVesselInventoryClickMixin {
    @Inject(
            method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void arcanevault$unlockSelectedWellspring(
            Slot slot,
            int slotId,
            int buttonNum,
            ContainerInput containerInput,
            CallbackInfo ci
    ) {
        if (!((Object) this instanceof InventoryScreen)
                || buttonNum != 1
                || slot == null
                || !slot.hasItem()
                || !slot.getItem().is(WellspringVesselItem.INSTANCE)) {
            return;
        }

        var selectedNode = SelectedTalentNode.getSelectedWellspring();
        if (selectedNode == null || !ClientPlayNetworking.canSend(WellspringUnlockPayload.TYPE)) {
            return;
        }

        ClientPlayNetworking.send(new WellspringUnlockPayload(selectedNode.toString()));
        ci.cancel();
    }
}
