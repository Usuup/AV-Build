package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.OathkeeperFinalForgingService;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Blocks extraction of any crafting result while a protected Sigil is in the recipe grid. */
@Mixin(ResultSlot.class)
public abstract class CraftingResultSlotMixin {
    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void arcanevault$rejectSigilCrafting(Player player, CallbackInfoReturnable<Boolean> cir) {
        var input = ((ResultSlotAccessor) this).arcanevault$getCraftSlots();
        if (OathkeeperFinalForgingService.containsProtectedSigil(input)) cir.setReturnValue(false);
    }
}
