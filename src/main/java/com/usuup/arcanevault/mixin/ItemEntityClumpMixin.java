package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.GroundItemClumpService;
import com.usuup.arcanevault.ItemEntityClumpAccess;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

@Mixin(ItemEntity.class)
public abstract class ItemEntityClumpMixin implements ItemEntityClumpAccess {
    @Unique
    private static final EntityDataAccessor<Integer> ARCANEVault_CLUMP_COUNT =
            SynchedEntityData.defineId(ItemEntity.class, EntityDataSerializers.INT);

    @Shadow private UUID target;

    @Override
    public UUID arcanevault$getTarget() {
        return target;
    }

    @Override
    public int arcanevault$getSyncedClumpCount() {
        return ((ItemEntity) (Object) this).getEntityData().get(ARCANEVault_CLUMP_COUNT);
    }

    @Override
    public void arcanevault$setSyncedClumpCount(int count) {
        ((ItemEntity) (Object) this).getEntityData().set(ARCANEVault_CLUMP_COUNT, Math.max(0, count));
    }

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void arcanevault$defineClumpCount(SynchedEntityData.Builder builder, CallbackInfo ci) {
        builder.define(ARCANEVault_CLUMP_COUNT, 0);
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

    @Inject(method = "teleport", at = @At("RETURN"))
    private void arcanevault$copyClumpAcrossPortal(TeleportTransition transition,
                                                    CallbackInfoReturnable<Entity> cir) {
        if (cir.getReturnValue() instanceof ItemEntity destination) {
            GroundItemClumpService.copyClumpAcrossTeleport((ItemEntity) (Object) this, destination);
        }
    }
}
