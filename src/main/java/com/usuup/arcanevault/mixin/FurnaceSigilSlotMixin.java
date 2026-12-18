package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.OathkeeperFinalForgingService;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Rejects the protected Sigil from vanilla furnace, smoker, and blast-furnace input/fuel slots. */
@Mixin(targets = {
        "net.minecraft.world.inventory.AbstractFurnaceMenu$1",
        "net.minecraft.world.inventory.AbstractFurnaceMenu$2"
})
public abstract class FurnaceSigilSlotMixin {
    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void arcanevault$rejectOathkeeperSigil(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (OathkeeperFinalForgingService.isProtectedSigil(stack)) cir.setReturnValue(false);
    }
}
