package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Deduplicated, player-radius-limited and tick-budgeted Dungeon generation queue. */
public final class DungeonGenerationQueue {
    public static final int PLAYER_RADIUS_CHUNKS = 7;
    private static final BlockPos GRID_ORIGIN = DungeonGenerator.GRID_ORIGIN;
    private static final Map<Long, PendingGroup> PENDING = new HashMap<>();
    private static GroupWork active;
    private static long observedSessionId = Long.MIN_VALUE;
    private static ServerLevel ownerLevel;

    private record PendingGroup(int x, int z, long sessionId, boolean priority) { }
    private record GroupWork(int x, int z, long sessionId, DungeonGenerator.GroupBuilder builder) { }

    private DungeonGenerationQueue() { }

    public static void register() {
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> {
            if (level.dimension().equals(DungeonDimensions.DUNGEON)) enqueueCandidatesForChunk(level, chunk);
        });
        ServerTickEvents.END_SERVER_TICK.register(DungeonGenerationQueue::tick);
    }

    static void tick(MinecraftServer server) {
        ServerLevel level = server.getLevel(DungeonDimensions.DUNGEON);
        if (level == null) return;
        if (ownerLevel != level) {
            ownerLevel = level;
            PENDING.clear();
            active = null;
            observedSessionId = Long.MIN_VALUE;
        }
        DungeonSavedData state = DungeonSavedData.get(level);
        long sessionId = state.sessionId();
        if (observedSessionId != sessionId) {
            observedSessionId = sessionId;
            if (active != null && active.sessionId() != sessionId) active = null;
            PENDING.entrySet().removeIf(entry -> entry.getValue().sessionId() != sessionId);
        }

        List<ServerPlayer> players = server.getPlayerList().getPlayers().stream()
                .filter(player -> player.isAlive() && player.level().dimension().equals(DungeonDimensions.DUNGEON))
                .toList();
        if (players.isEmpty()) return;

        discoverPlayerRadius(level, players, sessionId);
        pruneOutOfRange(players, sessionId);
        if (active != null && (active.sessionId() != sessionId || !withinRadius(active.x(), active.z(), players))) {
            active = null;
        }
        if (active != null) {
            if (!DungeonGenerator.allChunksLoaded(level, active.x(), active.z())) return;
            if (active.builder().step()) active = null;
            else if (active.builder().isAborted()) active = null;
            return;
        }

        List<PendingGroup> candidates = new ArrayList<>(PENDING.values());
        candidates.sort(Comparator
                .comparing(PendingGroup::priority).reversed()
                .thenComparingLong(group -> nearestDistanceSquared(group.x(), group.z(), players)));
        for (PendingGroup group : candidates) {
            if (group.sessionId() != sessionId) {
                PENDING.remove(DungeonSavedData.packCell(group.x(), group.z()));
                continue;
            }
            if (!withinRadius(group.x(), group.z(), players)) {
                PENDING.remove(DungeonSavedData.packCell(group.x(), group.z()));
                continue;
            }
            if (!DungeonGenerator.allChunksLoaded(level, group.x(), group.z())) continue;
            PENDING.remove(DungeonSavedData.packCell(group.x(), group.z()));
            active = new GroupWork(group.x(), group.z(), sessionId,
                    DungeonGenerator.createGroupBuilder(level, group.x(), group.z(), sessionId));
            active.builder().step();
            if (active.builder().isAborted()) active = null;
            return;
        }
    }

    static void enqueueSpawnGroup(ServerLevel level) {
        enqueue(level, 0, 0, true);
    }

    static void enqueueTrackedGroups(ServerLevel level, DungeonSavedData state) {
        for (long packed : state.cellSessionStamps().keySet()) {
            int cellX = DungeonSavedData.unpackCellX(packed);
            int cellZ = DungeonSavedData.unpackCellZ(packed);
            enqueue(level, Math.floorDiv(cellX, 2) * 2, Math.floorDiv(cellZ, 2) * 2, false);
        }
    }

    static void enqueueCandidatesForChunk(ServerLevel level, LevelChunk chunk) {
        ChunkPos pos = chunk.getPos();
        int minCellX = Math.floorDiv(pos.getMinBlockX() + 4, DungeonGenerator.CELL_SIZE);
        int maxCellX = Math.floorDiv(pos.getMaxBlockX() + 4, DungeonGenerator.CELL_SIZE);
        int minCellZ = Math.floorDiv(pos.getMinBlockZ() + 4, DungeonGenerator.CELL_SIZE);
        int maxCellZ = Math.floorDiv(pos.getMaxBlockZ() + 4, DungeonGenerator.CELL_SIZE);
        for (int x = minCellX; x <= maxCellX; x++) for (int z = minCellZ; z <= maxCellZ; z++) {
            enqueue(level, Math.floorDiv(x, 2) * 2, Math.floorDiv(z, 2) * 2, false);
        }
    }

    private static void discoverPlayerRadius(ServerLevel level, List<ServerPlayer> players, long sessionId) {
        for (ServerPlayer player : players) {
            int playerChunkX = Math.floorDiv(player.blockPosition().getX(), 16);
            int playerChunkZ = Math.floorDiv(player.blockPosition().getZ(), 16);
            int cellX = Math.floorDiv(player.blockPosition().getX() - GRID_ORIGIN.getX() + 4, DungeonGenerator.CELL_SIZE);
            int cellZ = Math.floorDiv(player.blockPosition().getZ() - GRID_ORIGIN.getZ() + 4, DungeonGenerator.CELL_SIZE);
            int centerX = Math.floorDiv(cellX, 2) * 2;
            int centerZ = Math.floorDiv(cellZ, 2) * 2;
            for (int gx = centerX - 14; gx <= centerX + 14; gx += 2) {
                for (int gz = centerZ - 14; gz <= centerZ + 14; gz += 2) {
                    if (groupWithinPlayerRadius(gx, gz, playerChunkX, playerChunkZ)) enqueue(level, gx, gz, false);
                }
            }
        }
    }

    private static void enqueue(ServerLevel level, int groupX, int groupZ, boolean priority) {
        DungeonSavedData state = DungeonSavedData.get(level);
        if (groupIsCurrent(state, groupX, groupZ)) return;
        long key = DungeonSavedData.packCell(groupX, groupZ);
        PendingGroup existing = PENDING.get(key);
        if (existing != null && existing.sessionId() == state.sessionId()) {
            if (priority && !existing.priority()) PENDING.put(key,
                    new PendingGroup(groupX, groupZ, state.sessionId(), true));
            return;
        }
        if (active != null && active.x() == groupX && active.z() == groupZ
                && active.sessionId() == state.sessionId()) return;
        PENDING.put(key, new PendingGroup(groupX, groupZ, state.sessionId(), priority));
    }

    private static boolean groupIsCurrent(DungeonSavedData state, int x, int z) {
        return state.cellStamp(x, z) == state.sessionId()
                && state.cellStamp(x + 1, z) == state.sessionId()
                && state.cellStamp(x, z + 1) == state.sessionId()
                && state.cellStamp(x + 1, z + 1) == state.sessionId();
    }

    private static void pruneOutOfRange(List<ServerPlayer> players, long sessionId) {
        Iterator<Map.Entry<Long, PendingGroup>> iterator = PENDING.entrySet().iterator();
        while (iterator.hasNext()) {
            PendingGroup group = iterator.next().getValue();
            if (group.sessionId() != sessionId || !withinRadius(group.x(), group.z(), players)) iterator.remove();
        }
    }

    private static boolean withinRadius(int groupX, int groupZ, List<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            if (groupWithinPlayerRadius(groupX, groupZ, Math.floorDiv(player.blockPosition().getX(), 16), Math.floorDiv(player.blockPosition().getZ(), 16))) return true;
        }
        return false;
    }

    private static boolean groupWithinPlayerRadius(int groupX, int groupZ, int playerChunkX, int playerChunkZ) {
        BlockPos origin = GRID_ORIGIN.offset(groupX * DungeonGenerator.CELL_SIZE - 4, 0,
                groupZ * DungeonGenerator.CELL_SIZE - 4);
        int maxX = origin.getX() + DungeonGenerator.LARGE_SIZE - 1;
        int maxZ = origin.getZ() + DungeonGenerator.LARGE_SIZE - 1;
        int minChunkX = Math.floorDiv(origin.getX(), 16);
        int maxChunkX = Math.floorDiv(maxX, 16);
        int minChunkZ = Math.floorDiv(origin.getZ(), 16);
        int maxChunkZ = Math.floorDiv(maxZ, 16);
        return minChunkX >= playerChunkX - PLAYER_RADIUS_CHUNKS
                && maxChunkX <= playerChunkX + PLAYER_RADIUS_CHUNKS
                && minChunkZ >= playerChunkZ - PLAYER_RADIUS_CHUNKS
                && maxChunkZ <= playerChunkZ + PLAYER_RADIUS_CHUNKS;
    }

    private static long nearestDistanceSquared(int groupX, int groupZ, List<ServerPlayer> players) {
        BlockPos origin = GRID_ORIGIN.offset(groupX * DungeonGenerator.CELL_SIZE + 5, 0,
                groupZ * DungeonGenerator.CELL_SIZE + 5);
        long best = Long.MAX_VALUE;
        for (ServerPlayer player : players) {
            long dx = (long) origin.getX() - player.blockPosition().getX();
            long dz = (long) origin.getZ() - player.blockPosition().getZ();
            best = Math.min(best, dx * dx + dz * dz);
        }
        return best;
    }

    static void resetForSession(ServerLevel level, DungeonSavedData state) {
        PENDING.clear();
        active = null;
        ownerLevel = level;
        observedSessionId = state.sessionId();
        enqueueTrackedGroups(level, state);
    }
    static boolean groupWithinPlayerRadiusForGameTest(int gx, int gz, int pcx, int pcz) {
        return groupWithinPlayerRadius(gx, gz, pcx, pcz);
    }
    static void startForGameTest(ServerLevel level, int x, int z) {
        long session = DungeonSavedData.get(level).sessionId();
        active = new GroupWork(x, z, session, DungeonGenerator.createGroupBuilder(level, x, z, session));
    }
    static int pendingCountForGameTest() { return PENDING.size(); }
    static boolean hasPendingForGameTest(int x, int z) {
        PendingGroup group = PENDING.get(DungeonSavedData.packCell(x, z));
        return group != null;
    }
    static void enqueueForGameTest(ServerLevel level, int x, int z, boolean priority) { enqueue(level, x, z, priority); }
    static void clearForGameTest() { PENDING.clear(); active = null; observedSessionId = Long.MIN_VALUE; ownerLevel = null; }
    static boolean isActiveForGameTest() { return active != null; }
    static String activePhaseForGameTest() { return active == null ? "" : active.builder().phaseName(); }
}