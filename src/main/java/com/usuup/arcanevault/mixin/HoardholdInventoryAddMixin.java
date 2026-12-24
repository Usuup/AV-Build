package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.HoardholdService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Inventory.class)
public abstract class HoardholdInventoryAddMixin {
    @Shadow @Final Player player;

    @Inject(method = "add(Lnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"), cancellable = true)
    private void arcanevault$storeInventoryOverflow(ItemStack offered,
                                                     CallbackInfoReturnable<Boolean> cir) {
        if (!(player instanceof ServerPlayer serverPlayer)
                || !HoardholdService.shouldHandleInventoryAdd(serverPlayer, offered)) return;
        HoardholdService.handleInventoryAdd(serverPlayer, offered);
        cir.setReturnValue(offered.isEmpty());
    }
}
