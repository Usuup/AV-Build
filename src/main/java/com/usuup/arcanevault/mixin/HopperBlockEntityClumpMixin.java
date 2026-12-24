package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.GroundItemClumpService;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.world.level.block.entity.HopperBlockEntity;

@Mixin(HopperBlockEntity.class)
public abstract class HopperBlockEntityClumpMixin {
    @Inject(method = "addItem(Lnet/minecraft/world/Container;Lnet/minecraft/world/entity/item/ItemEntity;)Z",
            at = @At("HEAD"), cancellable = true)
    private static void arcanevault$preserveClumpRemainder(Container container, ItemEntity entity,
                                                            CallbackInfoReturnable<Boolean> cir) {
        if (GroundItemClumpService.handleHopperPickup(container, entity)) {
            cir.setReturnValue(true);
        }
    }
}
