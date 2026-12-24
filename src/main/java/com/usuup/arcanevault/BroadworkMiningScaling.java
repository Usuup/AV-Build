package com.usuup.arcanevault;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.ArrayList;
import java.util.List;

/** Shared client/server effective-hardness calculation for Broadwork mining. */
public final class BroadworkMiningScaling {
    private static final ThreadLocal<Boolean> BASE_PROGRESS_GUARD = ThreadLocal.withInitial(() -> false);

    public record CellProgress(BlockPos pos, float baseProgress) {}

    private BroadworkMiningScaling() {}

    public static float scaleDestroyProgress(BlockState targetState, Player player,
                                             net.minecraft.world.level.BlockGetter getter,
                                             BlockPos targetPos, float baseTargetProgress) {
        if (BASE_PROGRESS_GUARD.get() || baseTargetProgress <= 0.0F
                || !(getter instanceof Level level) || !isActive(player)) return baseTargetProgress;

        BlockHitResult hit = targetHit(player, level, targetPos);
        if (hit == null) return baseTargetProgress;

        List<CellProgress> cells = collectCellProgress(player, level, targetPos, hit.getDirection());
        if (cells.size() <= 1) return baseTargetProgress;

        double reciprocalTotal = 0.0D;
        for (CellProgress cell : cells) {
            if (cell.baseProgress() > 0.0F) reciprocalTotal += 1.0D / cell.baseProgress();
        }
        if (reciprocalTotal <= 0.0D || !Double.isFinite(reciprocalTotal)) return baseTargetProgress;

        float combinedProgress = (float) (1.0D / reciprocalTotal);
        float scale = Math.min(1.0F, combinedProgress / baseTargetProgress);
        return baseTargetProgress * scale;
    }

    public static List<BlockPos> collectValidCells(Player player, Level level, BlockPos origin) {
        if (!isActive(player) || level == null || origin == null) return List.of();
        BlockHitResult hit = targetHit(player, level, origin);
        if (hit == null) return List.of();
        return collectCellProgress(player, level, origin, hit.getDirection())
                .stream().map(cell -> cell.pos().immutable()).toList();
    }

    private static List<CellProgress> collectCellProgress(Player player, Level level,
                                                           BlockPos origin, Direction hitFace) {
        ItemStack tool = player.getMainHandItem();
        BroadworkOrientationMode mode = player instanceof ServerPlayer serverPlayer
                ? BroadworkService.orientationModeForMining(serverPlayer)
                : BroadworkClientState.orientationMode();
        List<BlockPos> area = BroadworkArea.collect(origin, player.getYRot(), player.getXRot(), mode, hitFace);
        boolean horizontal = BroadworkArea.isHorizontal(player.getYRot(), player.getXRot(), mode, hitFace);
        ArrayList<CellProgress> valid = new ArrayList<>(9);

        boolean previous = BASE_PROGRESS_GUARD.get();
        BASE_PROGRESS_GUARD.set(true);
        try {
            for (BlockPos pos : area) {
                if (!level.hasChunkAt(pos)) continue;
                BlockState state = level.getBlockState(pos);
                if (state.isAir() || !BroadworkService.isBreakCompatible(state, tool)
                        || !player.hasCorrectToolForDrops(state)
                        || !BroadworkVisibility.isVisibleForPlane(level, player, origin, pos,
                                area, horizontal, hitFace)) continue;
                float progress = state.getDestroyProgress(player, level, pos);
                if (progress > 0.0F && Float.isFinite(progress)) {
                    valid.add(new CellProgress(pos.immutable(), progress));
                }
            }
        } finally {
            if (previous) BASE_PROGRESS_GUARD.set(true);
            else BASE_PROGRESS_GUARD.remove();
        }
        return List.copyOf(valid);
    }

    private static boolean isActive(Player player) {
        if (player == null || !player.isAlive() || player.isCreative() || player.isSpectator()
                || player.isShiftKeyDown() || !BroadworkService.isValidTool(player.getMainHandItem())) {
            return false;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            return BroadworkService.isEnabled(serverPlayer) && BroadworkService.isUnlocked(serverPlayer);
        }
        return BroadworkClientState.isEnabled();
    }

    private static BlockHitResult targetHit(Player player, Level level, BlockPos target) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(6.0D));
        var hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, CollisionContext.of(player)));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(target)
                ? (BlockHitResult) hit : null;
    }

    public static float combinedProgressForGameTest(float... baseProgresses) {
        double reciprocalTotal = 0.0D;
        for (float progress : baseProgresses) {
            if (progress > 0.0F && Float.isFinite(progress)) reciprocalTotal += 1.0D / progress;
        }
        return reciprocalTotal <= 0.0D ? 0.0F : (float) (1.0D / reciprocalTotal);
    }

    public static float scaleForGameTest(float baseTargetProgress, float... baseProgresses) {
        if (baseTargetProgress <= 0.0F) return 1.0F;
        return Math.min(1.0F, combinedProgressForGameTest(baseProgresses) / baseTargetProgress);
    }

    public static float scaledProgressForGameTest(float baseTargetProgress, float... baseProgresses) {
        return baseTargetProgress * scaleForGameTest(baseTargetProgress, baseProgresses);
    }
}
