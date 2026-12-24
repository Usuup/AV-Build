package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.BroadworkService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeBroadworkMiningMixin {
    @Shadow @Final protected ServerPlayer player;

    @Inject(method = "handleBlockBreakAction", at = @At("HEAD"), cancellable = true)
    private void arcanevault$accumulateBroadworkMining(BlockPos pos,
            ServerboundPlayerActionPacket.Action action, Direction direction,
            int maxY, int sequence, CallbackInfo ci) {
        if (BroadworkService.handleMiningAction(player, pos, action, direction)) ci.cancel();
    }
}
