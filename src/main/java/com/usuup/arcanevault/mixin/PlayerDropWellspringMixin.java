package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.WellspringVesselItem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Prevents manual drops/throws of the Wellspring Vessel while preserving container transfers. */
@Mixin(Player.class)
public abstract class PlayerDropWellspringMixin {
    @Inject(
            method = "drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void arcanevault$preventWellspringVesselDrop(
            ItemStack stack, boolean randomThrow, boolean retainOwnership,
            CallbackInfoReturnable<ItemEntity> cir) {
        if (stack != null && !stack.isEmpty() && stack.is(WellspringVesselItem.INSTANCE)) {
            cir.setReturnValue(null);
        }
    }
}
