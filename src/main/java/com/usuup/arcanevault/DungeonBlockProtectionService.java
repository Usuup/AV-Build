package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Server-authoritative player block protection for the UnboundDungeon dimension. */
public final class DungeonBlockProtectionService {
    private DungeonBlockProtectionService() { }

    public static void register() {
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) ->
                !shouldBlockPlayerMutation(level, pos));
    }

    public static boolean shouldBlockPlayerMutation(ResourceKey<Level> dimension) {
        return DungeonDimensions.DUNGEON.equals(dimension);
    }

    static boolean shouldBlockPlayerMutationForGameTest(boolean inDungeon, boolean insideSafeArea) {
        return inDungeon && !insideSafeArea;
    }

    public static boolean shouldBlockPlayerMutation(Level level, BlockPos pos) {
        if (level == null) return false;
        return shouldBlockPlayerMutationForGameTest(DungeonDimensions.DUNGEON.equals(level.dimension()),
                level instanceof ServerLevel serverLevel && DungeonSafeAreaService.isInsideSafeArea(serverLevel, pos));
    }
}
