package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.ElsewhereContent;
import com.usuup.arcanevault.ElsewhereProtectionService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Enforces Elsewhere ownership for every block implementing BucketPickup. */
@Mixin(BucketItem.class)
public abstract class ElsewhereBucketPickupMixin {
    @Redirect(
            method = "use",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/BucketPickup;pickupBlock(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/world/item/ItemStack;"
            )
    )
    private ItemStack arcanevault$guardBucketPickup(
            BucketPickup pickup, LivingEntity user, LevelAccessor level, BlockPos pos, BlockState state) {
        if (user instanceof ServerPlayer player && level instanceof ServerLevel serverLevel
                && serverLevel.dimension().equals(ElsewhereContent.ELSEWHERE_KEY)
                && !ElsewhereProtectionService.mayBreak(player, pos)) {
            return ItemStack.EMPTY;
        }

        ItemStack result = pickup.pickupBlock(user, level, pos, state);
        if (!result.isEmpty() && user instanceof ServerPlayer player
                && level instanceof ServerLevel serverLevel
                && serverLevel.dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) {
            ElsewhereProtectionService.onBlockBroken(player, pos, true);
        }
        return result;
    }
}
