package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.ElsewhereReplicationService;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Observes successful server-side source chunk mutations for one-way delta sync. */
@Mixin(LevelChunk.class)
public abstract class ElsewhereDeltaSyncMixin {
    @Shadow @Final private Level level;

    @Inject(method = "setBlockState", at = @At("TAIL"))
    private void arcanevault$queueOverworldDelta(
            BlockPos pos,
            BlockState state,
            int flags,
            CallbackInfoReturnable<BlockState> cir
    ) {
        if (cir.getReturnValue() == null || level.isClientSide()) return;
        ElsewhereReplicationService.onOverworldBlockChanged(level, pos);
    }
}
