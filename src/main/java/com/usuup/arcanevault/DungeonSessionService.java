package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/** Tick-reconciled occupancy lifecycle. Chunk callbacks never mutate Dungeon blocks. */
public final class DungeonSessionService {
    private DungeonSessionService() { }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            int dungeonPlayers = (int) server.getPlayerList().getPlayers().stream()
                    .filter(player -> player.isAlive()
                            && player.level().dimension().equals(DungeonDimensions.DUNGEON))
                    .count();
            reconcileOccupancy(server, dungeonPlayers);
        });
        DungeonGenerationQueue.register();
        DungeonAtmosphereService.register();
        DungeonProgressionService.register();
    }

    static void reconcileOccupancy(MinecraftServer server, int dungeonPlayers) {
        ServerLevel level = server.getLevel(DungeonDimensions.DUNGEON);
        if (level != null) reconcileOccupancy(level, dungeonPlayers);
    }

    static void reconcileOccupancy(ServerLevel level, int dungeonPlayers) {
        DungeonSavedData state = DungeonSavedData.get(level);
        if (dungeonPlayers > 0) {
            state.setSessionOccupied(true);
            return;
        }
        if (!state.isSessionOccupied()) return;

        state.setSessionOccupied(false);
        if (!DungeonResetService.isResetting(level)) state.advanceSession();
        DungeonGenerationQueue.resetForSession(level, state);
    }

    static void reconcileOccupancyForGameTest(ServerLevel level, int dungeonPlayers) {
        reconcileOccupancy(level, dungeonPlayers);
    }
}