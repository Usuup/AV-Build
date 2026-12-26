package com.usuup.arcanevault;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Idempotent player membership and chunk-safe regeneration for Dungeon sessions. */
public final class DungeonSessionService {
    private static final BlockPos GRID_ORIGIN = new BlockPos(0, 63, 0);

    private DungeonSessionService() { }

    public static void register() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();
            if (player.level().dimension().equals(DungeonDimensions.DUNGEON)
                    && player.level() instanceof ServerLevel dungeon) enter(dungeon, player);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer player = handler.getPlayer();
            if (player.level().dimension().equals(DungeonDimensions.DUNGEON)
                    && player.level() instanceof ServerLevel dungeon) exit(dungeon, player.getUUID());
        });
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> {
            if (origin.dimension().equals(DungeonDimensions.DUNGEON)) exit(origin, player.getUUID());
            if (destination.dimension().equals(DungeonDimensions.DUNGEON)) enter(destination, player);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            if (oldPlayer.level().dimension().equals(DungeonDimensions.DUNGEON)
                    && !newPlayer.level().dimension().equals(DungeonDimensions.DUNGEON)
                    && oldPlayer.level() instanceof ServerLevel dungeon) {
                exit(dungeon, oldPlayer.getUUID());
            }
            if (newPlayer.level().dimension().equals(DungeonDimensions.DUNGEON)
                    && newPlayer.level() instanceof ServerLevel dungeon) enter(dungeon, newPlayer);
        });
        ServerChunkEvents.CHUNK_LOAD.register((world, chunk) -> {
            if (world instanceof ServerLevel level && level.dimension().equals(DungeonDimensions.DUNGEON)) {
                onChunkLoaded(level, chunk);
            }
        });
        ServerLifecycleEvents.SERVER_STARTED.register(DungeonSessionService::onServerStarted);
    }

    private static void enter(ServerLevel level, ServerPlayer player) {
        DungeonSavedData.get(level).addActivePlayer(player.getUUID());
        int cellX = Math.floorDiv(player.blockPosition().getX() + 4, 9);
        int cellZ = Math.floorDiv(player.blockPosition().getZ() + 4, 9);
        DungeonGenerator.ensureCell(level, cellX, cellZ, DungeonSavedData.get(level));
    }

    private static void exit(ServerLevel level, UUID playerId) {
        DungeonSavedData state = DungeonSavedData.get(level);
        if (state.removeActivePlayerAndResetIfLast(playerId)) regenerateLoadedCells(level, state);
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

    private static void onServerStarted(MinecraftServer server) {
        ServerLevel level = server.getLevel(DungeonDimensions.DUNGEON);
        if (level == null) return;
        DungeonSavedData state = DungeonSavedData.get(level);
        if (state.resetOrphanedSession()) regenerateLoadedCells(level, state);
    }

    static void addPlayerForGameTest(DungeonSavedData state, UUID id) { state.addActivePlayer(id); }
    static boolean removePlayerForGameTest(DungeonSavedData state, UUID id) {
        return state.removeActivePlayerAndResetIfLast(id);
    }
}
