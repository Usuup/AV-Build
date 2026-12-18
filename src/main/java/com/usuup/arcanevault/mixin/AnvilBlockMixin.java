package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.OathkeeperFinalForgingService;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Injects at the declaring BlockBehaviour methods and narrows the hook to anvils only. */
@Mixin(value = BlockBehaviour.class, priority = 2000)
public abstract class AnvilBlockMixin {
    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void arcanevault$finalForgeBeforeVanilla(ItemStack stack, BlockState state, Level level,
            BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit,
            CallbackInfoReturnable<InteractionResult> cir) {
        if (!(state.getBlock() instanceof AnvilBlock)) return;
        InteractionResult result = OathkeeperFinalForgingService.tryHandleAnvilInteraction(player, level, pos, hand);
        if (result != InteractionResult.PASS) cir.setReturnValue(result);
    }

    @Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
    private void arcanevault$finalForgeWithoutHeldItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        if (!(state.getBlock() instanceof AnvilBlock)) return;
        InteractionResult result = OathkeeperFinalForgingService.tryHandleAnvilInteraction(
                player, level, pos, InteractionHand.MAIN_HAND);
        if (result != InteractionResult.PASS) cir.setReturnValue(result);
    }
}
