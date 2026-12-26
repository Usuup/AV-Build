package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Server-authoritative player block protection for the UnboundDungeon dimension. */
public final class DungeonBlockProtectionService {
    private DungeonBlockProtectionService() { }

    public static void register() {
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) ->
                !shouldBlockPlayerMutation(level.dimension()));
    }

    public static boolean shouldBlockPlayerMutation(ResourceKey<Level> dimension) {
        return DungeonDimensions.DUNGEON.equals(dimension);
    }
}
