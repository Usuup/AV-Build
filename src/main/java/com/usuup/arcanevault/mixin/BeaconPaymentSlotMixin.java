package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.OathkeeperFinalForgingService;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Prevents the custom Nether Star Sigil from entering the Beacon payment slot. */
@Mixin(targets = "net.minecraft.world.inventory.BeaconMenu$PaymentSlot")
public abstract class BeaconPaymentSlotMixin {
    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void arcanevault$rejectOathkeeperSigil(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (OathkeeperFinalForgingService.isProtectedSigil(stack)) cir.setReturnValue(false);
    }
}
