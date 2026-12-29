package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import java.util.Map;
import java.util.WeakHashMap;

/** Tick-reconciled occupancy lifecycle. Chunk callbacks never mutate Dungeon blocks. */
public final class DungeonSessionService {
    private static final long EMPTY_SESSION_GRACE_TICKS = 200L;
    private static final Map<ServerLevel, Long> EMPTY_SESSION_SINCE = new WeakHashMap<>();

    private DungeonSessionService() { }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            int dungeonPlayers = (int) server.getPlayerList().getPlayers().stream()
                    .filter(player -> player.level().dimension().equals(DungeonDimensions.DUNGEON))
                    .count(); // Dead players remain occupants until respawn/disconnect resolves.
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
        reconcileOccupancy(level, dungeonPlayers, level.getGameTime());
    }

    private static void reconcileOccupancy(ServerLevel level, int dungeonPlayers, long now) {
        DungeonSavedData state = DungeonSavedData.get(level);
        if (dungeonPlayers > 0) {
            state.setSessionOccupied(true);
            EMPTY_SESSION_SINCE.remove(level);
            return;
        }
        if (!state.isSessionOccupied() || DungeonResetService.isResetting(level)) return;
        long emptySince = EMPTY_SESSION_SINCE.computeIfAbsent(level, ignored -> now);
        if (now - emptySince < EMPTY_SESSION_GRACE_TICKS) return;
        EMPTY_SESSION_SINCE.remove(level);
        DungeonResetService.beginOrphanedSessionCleanup(level);
    }

    static void reconcileOccupancyForGameTest(ServerLevel level, int dungeonPlayers) {
        reconcileOccupancy(level, dungeonPlayers);
    }

    static void reconcileOccupancyForGameTest(ServerLevel level, int dungeonPlayers, long now) {
        reconcileOccupancy(level, dungeonPlayers, now);
    }
    static long emptySessionGraceTicksForGameTest() { return EMPTY_SESSION_GRACE_TICKS; }
}