package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.KarshaItem;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Container.class)
public interface ContainerKarshaStackLimitMixin {
    @Inject(method = "getMaxStackSize(Lnet/minecraft/world/item/ItemStack;)I", at = @At("HEAD"), cancellable = true)
    private static void arcanevault$allowKarshaStackSize(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if (stack.getItem() instanceof KarshaItem) cir.setReturnValue(stack.getMaxStackSize());
    }
}
