package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.DungeonBlockProtectionService;
import com.usuup.arcanevault.DungeonSafeAreaService;

import com.usuup.arcanevault.PlayerPlacedTreeData;
import com.usuup.arcanevault.SmartMineSelectorService;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
public abstract class BlockItemTreeProtectionMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void arcanevault$denyPlacementInUnboundDungeon(BlockPlaceContext context,
            CallbackInfoReturnable<InteractionResult> cir) {
        Player player = context.getPlayer();
        BlockPos placementPos = context.getClickedPos().relative(context.getClickedFace());
        if (player != null && context.getLevel() instanceof ServerLevel serverLevel
                && DungeonBlockProtectionService.shouldBlockPlayerMutation(serverLevel, placementPos)) {
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }

    @Inject(method = "place", at = @At("RETURN"))
    private void arcanevault$recordTreePlacement(BlockPlaceContext context,
            CallbackInfoReturnable<InteractionResult> cir) {
        InteractionResult result = cir.getReturnValue();
        if (result == null || !result.consumesAction()) return;
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (!(level instanceof ServerLevel serverLevel) || player == null) return;
        var pos = context.getClickedPos().relative(context.getClickedFace());
        if (serverLevel.getBlockState(pos).isAir()) pos = context.getClickedPos();
        var state = serverLevel.getBlockState(pos);
        DungeonSafeAreaService.onPlayerBlockPlaced(serverLevel, pos, state);
        SmartMineSelectorService.recordPlacedBlock(serverLevel, pos, state);
        if (state.is(net.minecraft.tags.BlockTags.LOGS)
                || state.is(net.minecraft.tags.BlockTags.LEAVES)
                 || net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().endsWith("_log")
                || net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().endsWith("_leaves")
                || net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().endsWith("_stem")
                || net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().endsWith("_hyphae")
                 || net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().endsWith("_wood")
                || net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().equals("mangrove_roots")
                || net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().equals("muddy_mangrove_roots")
                || net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().endsWith("_wart_block")
                || net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().equals("shroomlight")) {
            PlayerPlacedTreeData.get(serverLevel).add(pos);
        }
    }
}
