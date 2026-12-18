package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.OathkeeperFinalForgingService;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Guards slot zero only when it belongs to a registered vanilla furnace menu. */
@Mixin(Slot.class)
public abstract class FurnaceIngredientSlotMixin {
    @Shadow @Final protected Container container;
    @Shadow @Final protected int index;

    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void arcanevault$rejectOathkeeperSigil(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (index == 0 && OathkeeperFinalForgingService.isFurnaceContainer(container)
                && OathkeeperFinalForgingService.isProtectedSigil(stack)) {
            cir.setReturnValue(false);
        }
    }
}
