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

/** Guards small vanilla transaction inputs (furnace, anvil, grindstone) from consuming a protected Sigil. */
@Mixin(Slot.class)
public abstract class FurnaceIngredientSlotMixin {
    @Shadow @Final public Container container;
    @Shadow public int index;

    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void arcanevault$rejectOathkeeperSigil(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (container.getContainerSize() <= 3 && index < container.getContainerSize()
                && OathkeeperFinalForgingService.isProtectedSigil(stack)) {
            cir.setReturnValue(false);
        }
    }
}
