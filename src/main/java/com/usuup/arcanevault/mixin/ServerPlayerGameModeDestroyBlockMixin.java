package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.BroadworkService;
import com.usuup.arcanevault.ElsewhereProtectionService;
import com.usuup.arcanevault.SmartMineSelectorService;
import com.usuup.arcanevault.ToolTalentsService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeDestroyBlockMixin {
    @Shadow
    @Final
    protected ServerPlayer player;

    @Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
    private void arcanevault$protectElsewhereBlocks(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!ElsewhereProtectionService.mayBreak(player, pos)) cir.setReturnValue(false);
    }

    @Inject(method = "destroyBlock", at = @At("TAIL"))
    private void arcanevault$afterVanillaTriggerDurability(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        ToolTalentsService.onVanillaBlockBreakCompleted(player, pos, cir.getReturnValue());
        SmartMineSelectorService.onVanillaBlockBreakCompleted(player, pos, cir.getReturnValue());
        BroadworkService.onVanillaBlockBreakCompleted(player, pos, cir.getReturnValue());
        ElsewhereProtectionService.onBlockBroken(player, pos, cir.getReturnValue());
    }
}
