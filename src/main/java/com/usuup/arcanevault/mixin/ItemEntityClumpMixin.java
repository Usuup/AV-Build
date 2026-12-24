package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.GroundItemClumpService;
import com.usuup.arcanevault.ItemEntityClumpAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Mixin(ItemEntity.class)
public abstract class ItemEntityClumpMixin implements ItemEntityClumpAccess {
    @Shadow private UUID target;

    @Override
    public UUID arcanevault$getTarget() {
        return target;
    }

    @Inject(method = "setItem", at = @At("TAIL"))
    private void arcanevault$normalizeVisibleStack(ItemStack stack, CallbackInfo ci) {
        GroundItemClumpService.normalizeItemStack((ItemEntity) (Object) this, stack);
    }

    @Inject(method = "mergeWithNeighbours", at = @At("HEAD"), cancellable = true)
    private void arcanevault$replaceVanillaMerge(CallbackInfo ci) {
        if (GroundItemClumpService.isEnabled()) ci.cancel();
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void arcanevault$mergeNearbyClumps(CallbackInfo ci) {
        GroundItemClumpService.tick((ItemEntity) (Object) this);
    }

    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void arcanevault$splitClumpPickup(Player player, CallbackInfo ci) {
        ItemEntity entity = (ItemEntity) (Object) this;
        if (GroundItemClumpService.shouldHandlePlayerTouch(entity, player)) {
            GroundItemClumpService.handlePlayerTouch(entity, player);
            ci.cancel();
        }
    }
}
