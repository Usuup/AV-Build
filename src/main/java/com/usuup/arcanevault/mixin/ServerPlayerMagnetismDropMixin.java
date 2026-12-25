package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.HoardholdService;
import com.usuup.arcanevault.MagnetismService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMagnetismDropMixin {
    @Inject(
            method = "drop(Lnet/minecraft/world/item/ItemStack;ZLnet/minecraft/util/Prediction;)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("RETURN")
    )
    private void arcanevault$markManualDrop(ItemStack stack, boolean thrownFromHand, Prediction prediction,
                                             CallbackInfoReturnable<ItemEntity> cir) {
        ItemEntity item = cir.getReturnValue();
        if (item == null) return;
        ServerPlayer player = (ServerPlayer) (Object) this;
        HoardholdService.markIntentionalDrop(player, stack);
        if (thrownFromHand) item.addTag(MagnetismService.MANUAL_DROP_TAG);
    }
}
