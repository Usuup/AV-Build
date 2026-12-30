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
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Deduplicated, player-radius-limited and tick-budgeted Dungeon generation queue. */
public final class DungeonGenerationQueue {
    public static final int PLAYER_RADIUS_CHUNKS = 6;
    private static final int BUILDER_STEPS_PER_TICK = 2;
    private static final BlockPos GRID_ORIGIN = DungeonGenerator.GRID_ORIGIN;
    private static final class QueueState {
        final Map<Long, PendingGroup> pending = new HashMap<>();
        GroupWork active;
        long observedSessionId = Long.MIN_VALUE;
        final Map<java.util.UUID, Long> lastDiscoveryChunk = new HashMap<>();
        boolean resetLocked;
    }
    private static final Map<ServerLevel, QueueState> STATES = new java.util.WeakHashMap<>();
    private static QueueState state(ServerLevel level) { return STATES.computeIfAbsent(level, ignored -> new QueueState()); }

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
        List<ServerPlayer> players = server.getPlayerList().getPlayers().stream()
                .filter(player -> player.isAlive() && player.level().dimension().equals(DungeonDimensions.DUNGEON))
                .toList();
        tick(level, players, true);
    }

    static void tickForGameTest(ServerLevel level, List<ServerPlayer> players) {
        tick(level, players, false);
    }

    private static void tick(ServerLevel level, List<ServerPlayer> players, boolean discoverPlayers) {
        if (level == null || players == null || players.isEmpty()) return;
        QueueState queue = state(level);
        DungeonSavedData saved = DungeonSavedData.get(level);
        long sessionId = saved.sessionId();
        if (queue.resetLocked) return;
        if (queue.observedSessionId != sessionId) {
            queue.observedSessionId = sessionId;
            if (queue.active != null && queue.active.sessionId() != sessionId) {
                markGroupStale(saved, queue.active);
                queue.active = null;
            }
            queue.pending.entrySet().removeIf(entry -> entry.getValue().sessionId() != sessionId);
            queue.lastDiscoveryChunk.clear();
        }

        if (discoverPlayers) discoverPlayerRadius(level, players, sessionId, queue);
        pruneOutOfRange(queue, players, sessionId);
        if (queue.active != null && queue.active.sessionId() != sessionId) {
            markGroupStale(saved, queue.active);
            queue.active = null;
        }
        if (queue.active != null) {
            // Once a group starts, finish it even if the player walks beyond the discovery radius.
            // If its chunks unload, retain the builder and resume when those chunks are loaded again.
            if (!DungeonGenerator.allChunksLoaded(level, queue.active.x(), queue.active.z())) {
                // Do not let an unloaded, partially placed group block nearby work.
                // Its stale stamps guarantee a full clear/rebuild when its chunks load again.
                markGroupStale(saved, queue.active);
                queue.active = null;
                return;
            }
            advanceActiveBuilder(saved, queue);
            return;
        }

        PendingGroup best = null;
        long bestDistance = Long.MAX_VALUE;
        Iterator<Map.Entry<Long, PendingGroup>> iterator = queue.pending.entrySet().iterator();
        while (iterator.hasNext()) {
            PendingGroup group = iterator.next().getValue();
            if (group.sessionId() != sessionId || !withinRadius(group.x(), group.z(), players)) {
                iterator.remove();
                continue;
            }
            if (!DungeonGenerator.allChunksLoaded(level, group.x(), group.z())) continue;
            long distance = nearestDistanceSquared(group.x(), group.z(), players);
            if (best == null || (group.priority() && !best.priority())
                    || (group.priority() == best.priority() && distance < bestDistance)) {
                best = group;
                bestDistance = distance;
            }
        }
        if (best != null) {
            queue.pending.remove(DungeonSavedData.packCell(best.x(), best.z()));
            queue.active = new GroupWork(best.x(), best.z(), sessionId,
                    DungeonGenerator.createGroupBuilder(level, best.x(), best.z(), sessionId));
            advanceActiveBuilder(saved, queue);
        }
    }

    private static void advanceActiveBuilder(DungeonSavedData saved, QueueState queue) {
        for (int step = 0; step < BUILDER_STEPS_PER_TICK && queue.active != null; step++) {
            GroupWork work = queue.active;
            if (work.builder().step()) {
                queue.active = null;
                break;
            }
            if (work.builder().isAborted()) {
                markGroupStale(saved, work);
                queue.active = null;
                break;
            }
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

    private static void discoverPlayerRadius(ServerLevel level, List<ServerPlayer> players, long sessionId, QueueState queue) {
        Set<java.util.UUID> activePlayers = new HashSet<>();
        for (ServerPlayer player : players) {
            activePlayers.add(player.getUUID());
            int playerChunkX = Math.floorDiv(player.blockPosition().getX(), 16);
            int playerChunkZ = Math.floorDiv(player.blockPosition().getZ(), 16);
            long discoveryKey = DungeonSavedData.packCell(playerChunkX, playerChunkZ);
            if (Long.valueOf(discoveryKey).equals(queue.lastDiscoveryChunk.get(player.getUUID()))) continue;
            queue.lastDiscoveryChunk.put(player.getUUID(), discoveryKey);
            int cellX = Math.floorDiv(player.blockPosition().getX() - GRID_ORIGIN.getX() + 4, DungeonGenerator.CELL_SIZE);
            int cellZ = Math.floorDiv(player.blockPosition().getZ() - GRID_ORIGIN.getZ() + 4, DungeonGenerator.CELL_SIZE);
            int centerX = Math.floorDiv(cellX, 2) * 2;
            int centerZ = Math.floorDiv(cellZ, 2) * 2;
            for (int gx = centerX - PLAYER_RADIUS_CHUNKS * 2; gx <= centerX + PLAYER_RADIUS_CHUNKS * 2; gx += 2) {
                for (int gz = centerZ - PLAYER_RADIUS_CHUNKS * 2; gz <= centerZ + PLAYER_RADIUS_CHUNKS * 2; gz += 2) {
                    if (groupWithinPlayerRadius(gx, gz, playerChunkX, playerChunkZ)) enqueue(level, gx, gz, false);
                }
            }
        }
        queue.lastDiscoveryChunk.keySet().removeIf(playerId -> !activePlayers.contains(playerId));
    }

    private static boolean enqueue(ServerLevel level, int groupX, int groupZ, boolean priority) {
        DungeonSavedData state = DungeonSavedData.get(level);
        if (groupIsCurrent(state, groupX, groupZ)) return false;
        long key = DungeonSavedData.packCell(groupX, groupZ);
        QueueState queue = state(level);
        PendingGroup existing = queue.pending.get(key);
        if (existing != null && existing.sessionId() == state.sessionId()) {
            if (priority && !existing.priority()) queue.pending.put(key,
                    new PendingGroup(groupX, groupZ, state.sessionId(), true));
            return false;
        }
        if (queue.active != null && queue.active.x() == groupX && queue.active.z() == groupZ
                && queue.active.sessionId() == state.sessionId()) return false;
        queue.pending.put(key, new PendingGroup(groupX, groupZ, state.sessionId(), priority));
        return true;
    }

    private static boolean groupIsCurrent(DungeonSavedData state, int x, int z) {
        return state.cellStamp(x, z) == state.sessionId()
                && state.cellStamp(x + 1, z) == state.sessionId()
                && state.cellStamp(x, z + 1) == state.sessionId()
                && state.cellStamp(x + 1, z + 1) == state.sessionId();
    }

    private static void pruneOutOfRange(QueueState queue, List<ServerPlayer> players, long sessionId) {
        Iterator<Map.Entry<Long, PendingGroup>> iterator = queue.pending.entrySet().iterator();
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

    static int enqueueSafeAreaSurroundings(ServerLevel level, int gridX, int gridZ) {
        if (level == null) return 0;
        DungeonSafeAreaSavedData.AreaRecord area = DungeonSafeAreaSavedData.get(level).getArea(gridX, gridZ);
        BlockPos areaOrigin = area == null ? DungeonSafeAreaService.gridOrigin(gridX, gridZ)
                : new BlockPos(area.originX(), area.originY(), area.originZ());
        int sizeX = area == null ? 27 : area.sizeX();
        int sizeZ = area == null ? 27 : area.sizeZ();
        int minCellX = Math.floorDiv(areaOrigin.getX() - GRID_ORIGIN.getX() + 4, DungeonGenerator.CELL_SIZE);
        int minCellZ = Math.floorDiv(areaOrigin.getZ() - GRID_ORIGIN.getZ() + 4, DungeonGenerator.CELL_SIZE);
        int maxCellX = Math.floorDiv(areaOrigin.getX() + sizeX - 1 - GRID_ORIGIN.getX() + 4, DungeonGenerator.CELL_SIZE);
        int maxCellZ = Math.floorDiv(areaOrigin.getZ() + sizeZ - 1 - GRID_ORIGIN.getZ() + 4, DungeonGenerator.CELL_SIZE);
        int firstGroupX = Math.floorDiv(minCellX - 1, 2) * 2;
        int lastGroupX = Math.floorDiv(maxCellX + 1, 2) * 2;
        int firstGroupZ = Math.floorDiv(minCellZ - 1, 2) * 2;
        int lastGroupZ = Math.floorDiv(maxCellZ + 1, 2) * 2;
        int enqueued = 0;
        for (int groupX = firstGroupX; groupX <= lastGroupX; groupX += 2) {
            for (int groupZ = firstGroupZ; groupZ <= lastGroupZ; groupZ += 2) {
                boolean hasOpenCell = false;
                for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) {
                    if (!DungeonSafeAreaService.isGridCellProtected(level, groupX + dx, groupZ + dz)) {
                        hasOpenCell = true;
                    }
                }
                if (hasOpenCell && enqueue(level, groupX, groupZ, true)) enqueued++;
            }
        }
        return enqueued;
    }

    static int enqueueSafeAreaSurroundingsForGameTest(ServerLevel level, int gridX, int gridZ) {
        return enqueueSafeAreaSurroundings(level, gridX, gridZ);
    }

    static Set<Long> cancelForResetAndGetCells(ServerLevel level) {
        QueueState queue = state(level);
        DungeonSavedData saved = DungeonSavedData.get(level);
        Set<Long> cells = new HashSet<>(saved.cellSessionStamps().keySet());
        if (queue.active != null) {
            markGroupStale(saved, queue.active);
            for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++)
                cells.add(DungeonSavedData.packCell(queue.active.x() + dx, queue.active.z() + dz));
        }
        queue.resetLocked = true;
        queue.pending.clear();
        queue.active = null;
        return cells;
    }
    static void finishReset(ServerLevel level) {
        QueueState queue = state(level);
        queue.active = null;
        queue.resetLocked = false;
    }

    static void finishResetAfterClear(ServerLevel level, DungeonSavedData saved) {
        QueueState queue = state(level);
        queue.pending.clear();
        queue.active = null;
        queue.resetLocked = false;
        queue.observedSessionId = saved.sessionId();
        queue.lastDiscoveryChunk.clear();
    }
    static boolean isResetLocked(ServerLevel level) { return level != null && state(level).resetLocked; }
    static boolean isResetLockedForGameTest(ServerLevel level) { return isResetLocked(level); }
    static boolean hasActiveBuilder(ServerLevel level) { return level != null && state(level).active != null; }

    static boolean hasReadyPendingWork(ServerLevel level, List<ServerPlayer> players) {
        if (level == null || players == null || players.isEmpty()) return false;
        long sessionId = DungeonSavedData.get(level).sessionId();
        for (PendingGroup group : state(level).pending.values()) {
            if (group.sessionId() == sessionId && withinRadius(group.x(), group.z(), players)
                    && DungeonGenerator.allChunksLoaded(level, group.x(), group.z())) return true;
        }
        return false;
    }

    static boolean hasReadyPendingWorkForGameTest(ServerLevel level, List<ServerPlayer> players) {
        return hasReadyPendingWork(level, players);
    }

    private static void markGroupStale(DungeonSavedData saved, GroupWork group) {
        for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++)
            saved.markCellStale(group.x() + dx, group.z() + dz);
    }

    static void resetForSession(ServerLevel level, DungeonSavedData state) {
        QueueState queue = state(level);
        queue.pending.clear();
        if (queue.active != null) markGroupStale(state, queue.active);
        queue.active = null;
        queue.observedSessionId = state.sessionId();
        queue.lastDiscoveryChunk.clear();
        enqueueTrackedGroups(level, state);
    }
    static boolean groupWithinPlayerRadiusForGameTest(int gx, int gz, int pcx, int pcz) {
        return groupWithinPlayerRadius(gx, gz, pcx, pcz);
    }
    static void startForGameTest(ServerLevel level, int x, int z) {
        long session = DungeonSavedData.get(level).sessionId();
        state(level).active = new GroupWork(x, z, session, DungeonGenerator.createGroupBuilder(level, x, z, session));
    }
    static int pendingCountForGameTest(ServerLevel level) { return state(level).pending.size(); }
    static boolean hasPendingForGameTest(ServerLevel level, int x, int z) {
        return state(level).pending.containsKey(DungeonSavedData.packCell(x, z));
    }
    static boolean enqueueForGameTest(ServerLevel level, int x, int z, boolean priority) { return enqueue(level, x, z, priority); }
    static void clearForGameTest(ServerLevel level) { QueueState queue = state(level); queue.pending.clear(); queue.active = null; queue.resetLocked = false; queue.observedSessionId = Long.MIN_VALUE; queue.lastDiscoveryChunk.clear(); }
    static boolean isActiveForGameTest(ServerLevel level) { return state(level).active != null; }
    static boolean discoveryCacheContainsForGameTest(ServerLevel level, java.util.UUID playerId) {
        return state(level).lastDiscoveryChunk.containsKey(playerId);
    }
    static String activePhaseForGameTest(ServerLevel level) { QueueState queue = state(level); return queue.active == null ? "" : queue.active.builder().phaseName(); }
    static int builderStepsPerTickForGameTest() { return BUILDER_STEPS_PER_TICK; }
}