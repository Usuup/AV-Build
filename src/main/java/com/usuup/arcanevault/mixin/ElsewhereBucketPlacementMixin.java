package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.ElsewhereContent;
import com.usuup.arcanevault.ElsewhereProtectionService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Records Elsewhere ownership for fluid placement performed by ordinary buckets. */
@Mixin(BucketItem.class)
public abstract class ElsewhereBucketPlacementMixin {
    @Inject(
            method = "emptyContents(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/BlockHitResult;)Z",
            at = @At("RETURN")
    )
    private void arcanevault$recordBucketPlacement(
            LivingEntity user,
            Level level,
            BlockPos pos,
            BlockHitResult hitResult,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!cir.getReturnValue()
                || !(user instanceof ServerPlayer player)
                || !(level instanceof ServerLevel serverLevel)
                || !serverLevel.dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) return;

        ElsewhereProtectionService.onBlockPlaced(player, serverLevel, pos);
    }
}
