package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.OathkeeperFinalForgingService;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.ResultSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Blocks extraction of any crafting result while a protected Sigil is in the recipe grid. */
@Mixin(ResultSlot.class)
public abstract class CraftingResultSlotMixin {
    @Inject(method = "remove", at = @At("HEAD"), cancellable = true)
    private void arcanevault$rejectSigilCrafting(int amount,
            CallbackInfoReturnable<ItemStack> cir) {
        var input = ((ResultSlotAccessor) this).arcanevault$getCraftSlots();
        if (OathkeeperFinalForgingService.containsProtectedSigil(input)) {
            cir.setReturnValue(ItemStack.EMPTY);
        }
    }

    @Inject(method = "onTake", at = @At("HEAD"), cancellable = true)
    private void arcanevault$preventSigilConsumption(Player player, ItemStack carried,
            CallbackInfo ci) {
        var input = ((ResultSlotAccessor) this).arcanevault$getCraftSlots();
        if (OathkeeperFinalForgingService.containsProtectedSigil(input)) ci.cancel();
    }
}
