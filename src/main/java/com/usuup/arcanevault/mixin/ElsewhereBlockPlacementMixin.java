package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.ElsewhereContent;
import com.usuup.arcanevault.ElsewhereProtectionService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Records block ownership only after a successful server-side placement. */
@Mixin(BlockItem.class)
public abstract class ElsewhereBlockPlacementMixin {
    @Inject(method = "place", at = @At("RETURN"))
    private void arcanevault$recordElsewherePlacement(
            BlockPlaceContext context,
            CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (!cir.getReturnValue().consumesAction()) return;
        if (!(context.getLevel() instanceof ServerLevel level)
                || !(context.getPlayer() instanceof ServerPlayer player)
                || !level.dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) return;

        var pos = context.getClickedPos();
        if (!level.getBlockState(pos).isAir()) {
            ElsewhereProtectionService.onBlockPlaced(player, level, pos);
        }
    }
}
