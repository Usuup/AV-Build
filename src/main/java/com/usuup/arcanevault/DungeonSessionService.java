package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.HashSet;
import java.util.Set;

/** Tick-reconciled occupancy and chunk-safe regeneration for Dungeon sessions. */
public final class DungeonSessionService {
    private static final BlockPos GRID_ORIGIN = new BlockPos(0, 63, 0);

    private DungeonSessionService() { }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            int dungeonPlayers = (int) server.getPlayerList().getPlayers().stream()
                    .filter(player -> player.isAlive()
                            && player.level().dimension().equals(DungeonDimensions.DUNGEON))
                    .count();
            reconcileOccupancy(server, dungeonPlayers);
        });

        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
            if (level.dimension().equals(DungeonDimensions.DUNGEON)) onChunkLoaded(level, chunk);
        });
    }

    /** Testable server entry point; the count is computed from live, alive Dungeon players. */
    static void reconcileOccupancy(MinecraftServer server, int dungeonPlayers) {
        ServerLevel level = server.getLevel(DungeonDimensions.DUNGEON);
        if (level != null) reconcileOccupancy(level, dungeonPlayers);
    }

    /** Package-visible overload lets GameTests exercise transitions without synthetic player entities. */
    static void reconcileOccupancy(ServerLevel level, int dungeonPlayers) {
        DungeonSavedData state = DungeonSavedData.get(level);
        if (dungeonPlayers > 0) {
            state.setSessionOccupied(true);
            return;
        }
        if (!state.isSessionOccupied()) return;

        state.setSessionOccupied(false);
        state.advanceSession();
        regenerateLoadedCells(level, state);
    }

    private static void regenerateLoadedCells(ServerLevel level, DungeonSavedData state) {
        Set<Long> handled = new HashSet<>();
        for (long packed : state.cellSessionStamps().keySet()) {
            int x = DungeonSavedData.unpackCellX(packed);
            int z = DungeonSavedData.unpackCellZ(packed);
            int anchorX = Math.floorDiv(x, 2) * 2;
            int anchorZ = Math.floorDiv(z, 2) * 2;
            long anchor = DungeonSavedData.packCell(anchorX, anchorZ);
            if (!handled.add(anchor)) continue;
            // regenerateGroup checks every chunk intersecting the complete 18x9x18 AABB.
            // Incomplete groups retain their old stamps and regenerate lazily on next access.
            DungeonGenerator.regenerateGroup(level, GRID_ORIGIN, anchorX, anchorZ, state);
        }
    }

    private static void onChunkLoaded(ServerLevel level, LevelChunk chunk) {
        int minCellX = Math.floorDiv(chunk.getPos().getMinBlockX() + 4, 9);
        int maxCellX = Math.floorDiv(chunk.getPos().getMaxBlockX() + 4, 9);
        int minCellZ = Math.floorDiv(chunk.getPos().getMinBlockZ() + 4, 9);
        int maxCellZ = Math.floorDiv(chunk.getPos().getMaxBlockZ() + 4, 9);
        DungeonSavedData state = DungeonSavedData.get(level);
        for (int x = minCellX - 1; x <= maxCellX + 1; x++) {
            for (int z = minCellZ - 1; z <= maxCellZ + 1; z++) {
                DungeonGenerator.ensureCell(level, x, z, state);
            }
        }
    }

    static void reconcileOccupancyForGameTest(ServerLevel level, int dungeonPlayers) {
        reconcileOccupancy(level, dungeonPlayers);
    }
}
