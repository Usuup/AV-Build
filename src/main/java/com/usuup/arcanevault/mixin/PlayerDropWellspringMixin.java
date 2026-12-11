package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.WellspringVesselItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Prediction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Prevents manual drops/throws of the Wellspring Vessel while preserving container transfers. */
@Mixin(LivingEntity.class)
public abstract class PlayerDropWellspringMixin {
    @Inject(
            method = "drop(Lnet/minecraft/world/item/ItemStack;ZLnet/minecraft/util/Prediction;)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void arcanevault$preventWellspringVesselDrop(
            ItemStack stack, boolean thrownFromHand, Prediction prediction,
            CallbackInfoReturnable<ItemEntity> cir) {
        if ((Object) this instanceof Player
                && stack != null && !stack.isEmpty() && stack.is(WellspringVesselItem.INSTANCE)) {
            cir.setReturnValue(null);
        }
    }
}
