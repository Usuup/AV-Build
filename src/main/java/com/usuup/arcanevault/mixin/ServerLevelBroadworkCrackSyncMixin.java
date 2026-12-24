package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.BroadworkMiningScaling;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Mixin(ServerLevel.class)
public abstract class ServerLevelBroadworkCrackSyncMixin {
    private record CrackSnapshot(BlockPos origin, List<BlockPos> cells) {}
    private static final Map<UUID, CrackSnapshot> ARCANEVAULT_ACTIVE_CRACKS = new HashMap<>();
    private static final ThreadLocal<Boolean> ARCANEVAULT_SYNCING_CRACKS = ThreadLocal.withInitial(() -> false);

    @Inject(method = "destroyBlockProgress", at = @At("HEAD"))
    private void arcanevault$syncBroadworkCrackStages(int breakerId, BlockPos pos, int progress, CallbackInfo ci) {
        if (ARCANEVAULT_SYNCING_CRACKS.get()) return;
        ServerLevel level = (ServerLevel) (Object) this;
        Entity entity = level.getEntity(breakerId);
        if (!(entity instanceof ServerPlayer player)) return;

        CrackSnapshot previous = ARCANEVAULT_ACTIVE_CRACKS.get(player.getUUID());
        List<BlockPos> cells;
        if (progress < 0) {
            if (previous == null || !previous.origin().equals(pos)) return;
            ARCANEVAULT_ACTIVE_CRACKS.remove(player.getUUID());
            cells = previous.cells();
        } else {
            if (previous != null && !previous.origin().equals(pos)) {
                arcanevault$broadcast(level, breakerId, previous.origin(), previous.cells(), -1);
            }
            cells = BroadworkMiningScaling.collectValidCells(player, level, pos);
            if (cells.size() <= 1) {
                if (previous != null) {
                    ARCANEVAULT_ACTIVE_CRACKS.remove(player.getUUID());
                    arcanevault$broadcast(level, breakerId, previous.origin(), previous.cells(), -1);
                }
                return;
            }
            ARCANEVAULT_ACTIVE_CRACKS.put(player.getUUID(), new CrackSnapshot(pos.immutable(), cells));
        }
        arcanevault$broadcast(level, breakerId, pos, cells, progress);
    }

    private void arcanevault$broadcast(ServerLevel level, int breakerId, BlockPos origin,
                                       List<BlockPos> cells, int progress) {
        ARCANEVAULT_SYNCING_CRACKS.set(true);
        try {
            for (BlockPos cell : cells) {
                if (!cell.equals(origin)) level.destroyBlockProgress(breakerId, cell, progress);
            }
        } finally {
            ARCANEVAULT_SYNCING_CRACKS.remove();
        }
    }
}
