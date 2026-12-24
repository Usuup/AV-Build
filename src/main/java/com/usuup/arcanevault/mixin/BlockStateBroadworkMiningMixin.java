package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.BroadworkMiningScaling;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateBroadworkMiningMixin {
    @Inject(method = "getDestroyProgress", at = @At("RETURN"), cancellable = true)
    private void arcanevault$applyEffectiveHardness(Player player, BlockGetter level, BlockPos pos,
                                                     CallbackInfoReturnable<Float> cir) {
        float base = cir.getReturnValue();
        float scaled = BroadworkMiningScaling.scaleDestroyProgress(
                (BlockState) (Object) this, player, level, pos, base);
        if (scaled != base) cir.setReturnValue(scaled);
    }
}
