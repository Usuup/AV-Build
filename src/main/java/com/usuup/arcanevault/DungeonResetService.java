package com.usuup.arcanevault;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.Container;
import net.minecraft.world.phys.AABB;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
/** Last-player exit flow: safe spawn, visible reset, then return to the saved dimension. */
public final class DungeonResetService {
    private static final int BLOCK_POSITIONS_PER_TICK = 8192;
    private static final int ENTITY_DISCARDS_PER_TICK = 128;
    private static final int HUD_SYNC_INTERVAL_TICKS = 10;
    private static final int SPAWN_CORE_BARRIER_RADIUS = 14;
    private static final int NAUSEA_REFRESH_INTERVAL_TICKS = 100;
    private static final int NAUSEA_DURATION_TICKS = 220;
    private static final Map<ServerLevel, ResetState> ACTIVE = new java.util.WeakHashMap<>();
    private record CellSlice(int minX, int minZ, int width, int depth, int height) {
        int size() { return width * depth * height; }
    }
    private static final class ChunkTask {
        final int x, z;
        final List<CellSlice> slices = new ArrayList<>();
        final Set<Long> cellKeys = new HashSet<>();
        int sliceIndex, positionIndex, verifySliceIndex, verifyPositionIndex, totalPositions;
        boolean entitiesCleared;
        ChunkTask(int x, int z) { this.x = x; this.z = z; }
    }
    private static final class ResetState {
        final List<ChunkTask> chunks;
        final int totalBlocks;
        final DungeonSavedData.ReturnLocation destination;
        final List<BlockPos> barrierPositions;
        final Set<BlockPos> barrierPositionSet;
        final Map<Long, Integer> remainingChunkTasks;
        final Set<UUID> preservedSafeAreaEntities;
        final Set<Long> cellsCleared = new HashSet<>();
        ServerPlayer player;
        int chunkIndex, processedChunks, processedBlocks, elapsedTicks, deferredChunks;
        ResetState(List<ChunkTask> chunks, int totalBlocks, ServerPlayer player,
                   DungeonSavedData.ReturnLocation destination, List<BlockPos> barrierPositions,
                   Map<Long, Integer> remainingChunkTasks, Set<UUID> preservedSafeAreaEntities) {
            this.chunks = chunks; this.totalBlocks = totalBlocks; this.player = player;
            this.destination = destination; this.barrierPositions = List.copyOf(barrierPositions);
            this.remainingChunkTasks = new HashMap<>(remainingChunkTasks);
            this.barrierPositionSet = new HashSet<>(barrierPositions);
            this.preservedSafeAreaEntities = Set.copyOf(preservedSafeAreaEntities);
        }
    }
    private DungeonResetService() { }
    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(DungeonResetHudSyncPayload.TYPE, DungeonResetHudSyncPayload.CODEC);
        ServerTickEvents.END_SERVER_TICK.register(DungeonResetService::tick);
    }
    static boolean beginOrphanedSessionCleanup(ServerLevel level) {
        if (level == null || ACTIVE.containsKey(level)) return false;
        DungeonSavedData saved = DungeonSavedData.get(level);
        Set<Long> cells = new HashSet<>(DungeonGenerationQueue.cancelForResetAndGetCells(level));
        cells.addAll(saved.cellSessionStamps().keySet());
        saved.setSessionOccupied(false);
        saved.advanceSession();
        ACTIVE.put(level, createState(level, cells, null, null, List.of()));
        return true;
    }

    static boolean beginLastPlayerExit(ServerLevel level, ServerPlayer player, DungeonSavedData.ReturnLocation destination) {
        return beginLastPlayerExit(level, player, destination, false);
    }

    static boolean beginLastPlayerExit(ServerLevel level, ServerPlayer player,
                                       DungeonSavedData.ReturnLocation destination, boolean keepPlayerInSafeArea) {
        if (level == null || ACTIVE.containsKey(level) || player == null || destination == null) return false;
        if (keepPlayerInSafeArea) {
            if (!DungeonSafeAreaService.isInsideSafeArea(level, player.blockPosition())) return false;
        } else {
            if (!DungeonGenerator.ensureStaticSpawnRoom(level)) return false;
            BlockPos spawn = new BlockPos(0, 64, 0);
            if (!level.getBlockState(spawn.below()).isSolidRender() || !level.getBlockState(spawn).isAir()
                    || !level.getBlockState(spawn.above()).isAir()) return false;
        }
        DungeonSavedData saved = DungeonSavedData.get(level);
        saved.setSessionOccupied(true);
        saved.advanceSession();
        List<BlockPos> barrierPositions = keepPlayerInSafeArea ? List.of() : placeBarrierBoundary(level);
        if (!keepPlayerInSafeArea
                && !player.teleportTo(level, 0.5D, 64.0D, 0.5D, Set.of(), player.getYRot(), player.getXRot(), true)) {
            removeBarrierBoundary(level, barrierPositions);
            return false;
        }
        Set<Long> cells = DungeonGenerationQueue.cancelForResetAndGetCells(level);
        ResetState reset = createState(level, cells, player, destination, barrierPositions);
        ACTIVE.put(level, reset);
        applyNausea(player);
        syncHud(player, reset, true);
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "Dungeon sedang dibersihkan. Kamu akan dikembalikan setelah reset selesai."), true);
        return true;
    }
    private static ResetState createState(ServerLevel level, Set<Long> cells, ServerPlayer player,
                                          DungeonSavedData.ReturnLocation destination,
                                          List<BlockPos> barrierPositions) {
        Map<Long, ChunkTask> tasks = new HashMap<>();
        int totalBlocks = 0;
        DungeonSavedData saved = DungeonSavedData.get(level);
        for (long packed : cells) {
            int cellX = DungeonSavedData.unpackCellX(packed), cellZ = DungeonSavedData.unpackCellZ(packed);
            if (DungeonGenerator.isStaticSpawnRoomCell(cellX, cellZ)) continue; // permanent 3x3 spawn core
            int cellHeight = saved.cellHeight(cellX, cellZ);
            int minX = DungeonGenerator.GRID_ORIGIN.getX() + cellX * DungeonGenerator.CELL_SIZE - 4;
            int minZ = DungeonGenerator.GRID_ORIGIN.getZ() + cellZ * DungeonGenerator.CELL_SIZE - 4;
            int maxX = minX + DungeonGenerator.CELL_SIZE - 1, maxZ = minZ + DungeonGenerator.CELL_SIZE - 1;
            for (int chunkX = Math.floorDiv(minX, 16); chunkX <= Math.floorDiv(maxX, 16); chunkX++) {
                int sliceMinX = Math.max(minX, chunkX * 16), sliceMaxX = Math.min(maxX, chunkX * 16 + 15);
                for (int chunkZ = Math.floorDiv(minZ, 16); chunkZ <= Math.floorDiv(maxZ, 16); chunkZ++) {
                    int sliceMinZ = Math.max(minZ, chunkZ * 16), sliceMaxZ = Math.min(maxZ, chunkZ * 16 + 15);
                    final int cx = chunkX, cz = chunkZ;
                    long key = DungeonSavedData.packCell(cx, cz);
                    ChunkTask task = tasks.computeIfAbsent(key, ignored -> new ChunkTask(cx, cz));
                    task.cellKeys.add(packed);
                    CellSlice slice = new CellSlice(sliceMinX, sliceMinZ, sliceMaxX - sliceMinX + 1,
                            sliceMaxZ - sliceMinZ + 1, cellHeight);
                    task.slices.add(slice);
                    task.totalPositions += slice.size();
                    totalBlocks += slice.size();
                }
            }
        }
        List<ChunkTask> ordered = new ArrayList<>(tasks.values());
        ordered.sort(Comparator.comparingLong(task -> (long) task.x * task.x + (long) task.z * task.z));
        Map<Long, Integer> remainingChunkTasks = new HashMap<>();
        for (ChunkTask task : ordered) {
            for (long cellKey : task.cellKeys) remainingChunkTasks.merge(cellKey, 1, Integer::sum);
        }

        // Preserve only entities that were already inside a protected Safe Area when reset began.
        // A dropped item that later falls into that area must still be removed with the old session.
        Set<UUID> preservedSafeAreaEntities = new HashSet<>();
        for (ChunkTask task : ordered) {
            for (Entity entity : level.getEntities((Entity) null, fullChunkArea(level, task.x, task.z),
                    candidate -> !(candidate instanceof Player)
                            && DungeonSafeAreaService.isInsideSafeArea(level, candidate.blockPosition()))) {
                preservedSafeAreaEntities.add(entity.getUUID());
            }
        }
        return new ResetState(ordered, totalBlocks, player, destination, barrierPositions,
                remainingChunkTasks, preservedSafeAreaEntities);
    }
    private static void tick(MinecraftServer server) {
        for (Map.Entry<ServerLevel, ResetState> entry : new ArrayList<>(ACTIVE.entrySet())) {
            ServerLevel level = entry.getKey();
            ResetState reset = entry.getValue();
            reset.elapsedTicks++;
            if (reset.player != null && reset.player.isAlive() && reset.player.level() == level) {
                if (reset.elapsedTicks % NAUSEA_REFRESH_INTERVAL_TICKS == 0) applyNausea(reset.player);
                if (reset.elapsedTicks % HUD_SYNC_INTERVAL_TICKS == 0) syncHud(reset.player, reset, true);
            }
            processChunkBudget(level, reset);
            if (reset.chunkIndex >= reset.chunks.size()) finish(level, reset);
        }
    }
    private static void processChunkBudget(ServerLevel level, ResetState reset) {
        int blockBudget = BLOCK_POSITIONS_PER_TICK;
        int entityBudget = ENTITY_DISCARDS_PER_TICK;
        while (blockBudget > 0 && reset.chunkIndex < reset.chunks.size()) {
            ChunkTask task = reset.chunks.get(reset.chunkIndex);
            if (!chunkReadyForResetForGameTest(level.getChunkSource().hasChunk(task.x, task.z))) {
                // Unloaded chunks remain stale and are rebuilt lazily on a future natural chunk load.
                // Reset never force-loads chunks or holds the player for distant unloaded regions.
                reset.deferredChunks++;
                reset.chunkIndex++;
                continue;
            }
            if (!task.entitiesCleared) {
                entityBudget -= discardChunkEntities(level, reset, task.x, task.z, entityBudget);
                if (hasNonPlayerEntities(level, reset, task.x, task.z)) return;
                task.entitiesCleared = true;
            }
            while (blockBudget > 0 && task.sliceIndex < task.slices.size()) {
                CellSlice slice = task.slices.get(task.sliceIndex);
                int sliceSize = slice.size();
                if (task.positionIndex >= sliceSize) { task.sliceIndex++; task.positionIndex = 0; continue; }
                int plane = slice.width() * slice.depth();
                int x = slice.minX() + task.positionIndex % slice.width();
                int z = slice.minZ() + (task.positionIndex / slice.width()) % slice.depth();
                int y = DungeonGenerator.GRID_ORIGIN.getY() + task.positionIndex / plane;
                task.positionIndex++;
                BlockPos pos = new BlockPos(x, y, z);
                if (reset.barrierPositionSet.contains(pos) || DungeonSafeAreaService.isInsideSafeArea(level, pos)) { blockBudget--; continue; }
                BlockState blockState = level.getBlockState(pos);
                if (blockState.hasBlockEntity()) {
                    BlockEntity blockEntity = level.getBlockEntity(pos);
                    if (blockEntity instanceof Container container) container.clearContent();
                }
                if (!blockState.isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                reset.processedBlocks++;
                blockBudget--;
            }
            if (task.sliceIndex < task.slices.size()) continue;

            while (blockBudget > 0 && task.verifySliceIndex < task.slices.size()) {
                CellSlice slice = task.slices.get(task.verifySliceIndex);
                int sliceSize = slice.size();
                if (task.verifyPositionIndex >= sliceSize) {
                    task.verifySliceIndex++;
                    task.verifyPositionIndex = 0;
                    continue;
                }
                int plane = slice.width() * slice.depth();
                int x = slice.minX() + task.verifyPositionIndex % slice.width();
                int z = slice.minZ() + (task.verifyPositionIndex / slice.width()) % slice.depth();
                int y = DungeonGenerator.GRID_ORIGIN.getY() + task.verifyPositionIndex / plane;
                task.verifyPositionIndex++;
                BlockPos pos = new BlockPos(x, y, z);
                if (reset.barrierPositionSet.contains(pos) || DungeonSafeAreaService.isInsideSafeArea(level, pos)) { blockBudget--; continue; }
                if (!level.getBlockState(pos).isAir()) {
                    BlockEntity blockEntity = level.getBlockEntity(pos);
                    if (blockEntity instanceof Container container) container.clearContent();
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    task.verifySliceIndex = 0;
                    task.verifyPositionIndex = 0;
                }
                blockBudget--;
            }
            if (task.verifySliceIndex < task.slices.size()) continue;

            entityBudget -= discardChunkEntities(level, reset, task.x, task.z, entityBudget);
            if (hasNonPlayerEntities(level, reset, task.x, task.z)) {
                task.verifySliceIndex = 0;
                task.verifyPositionIndex = 0;
                task.entitiesCleared = false;
                return;
            }

            reset.processedChunks++;
            for (long cellKey : task.cellKeys) {
                int remaining = reset.remainingChunkTasks.getOrDefault(cellKey, 1) - 1;
                if (remaining <= 0) {
                    reset.remainingChunkTasks.remove(cellKey);
                    reset.cellsCleared.add(cellKey);
                } else {
                    reset.remainingChunkTasks.put(cellKey, remaining);
                }
            }
            reset.chunkIndex++;
        }
    }
    private static AABB fullChunkArea(ServerLevel level, int chunkX, int chunkZ) {
        return new AABB(chunkX * 16.0D, level.getMinY(), chunkZ * 16.0D,
                chunkX * 16.0D + 16.0D, level.getMaxY() + 1.0D, chunkZ * 16.0D + 16.0D);
    }

    private static int discardChunkEntities(ServerLevel level, ResetState reset, int chunkX, int chunkZ, int budget) {
        if (budget <= 0) return 0;
        AABB area = fullChunkArea(level, chunkX, chunkZ);
        List<Entity> entities = level.getEntities((Entity) null, area,
                candidate -> !(candidate instanceof Player)
                        && !reset.preservedSafeAreaEntities.contains(candidate.getUUID()));
        int removed = 0;
        for (Entity entity : entities) {
            if (removed >= budget) break;
            entity.discard();
            removed++;
        }
        return removed;
    }

    private static boolean hasNonPlayerEntities(ServerLevel level, ResetState reset, int chunkX, int chunkZ) {
        return !level.getEntities((Entity) null, fullChunkArea(level, chunkX, chunkZ),
                candidate -> !(candidate instanceof Player)
                        && !reset.preservedSafeAreaEntities.contains(candidate.getUUID())).isEmpty();
    }

    static void discardChunkEntitiesForGameTest(ServerLevel level, int chunkX, int chunkZ) {
        AABB area = fullChunkArea(level, chunkX, chunkZ);
        Set<UUID> preserved = new HashSet<>();
        for (Entity entity : level.getEntities((Entity) null, area,
                candidate -> !(candidate instanceof Player)
                        && DungeonSafeAreaService.isInsideSafeArea(level, candidate.blockPosition()))) {
            preserved.add(entity.getUUID());
        }
        while (!level.getEntities((Entity) null, area,
                candidate -> !(candidate instanceof Player) && !preserved.contains(candidate.getUUID())).isEmpty()) {
            int removed = discardChunkEntitiesForGameTestStep(level, area, preserved);
            if (removed <= 0) break;
        }
    }

    private static int discardChunkEntitiesForGameTestStep(ServerLevel level, AABB area, Set<UUID> preserved) {
        List<Entity> entities = level.getEntities((Entity) null, area,
                candidate -> !(candidate instanceof Player) && !preserved.contains(candidate.getUUID()));
        int removed = 0;
        for (Entity entity : entities) {
            entity.discard();
            removed++;
        }
        return removed;
    }

    static boolean clearCellForGameTest(ServerLevel level, int cellX, int cellZ) {
        return clearCellForGameTest(level, cellX, cellZ, null);
    }

    static boolean clearCellForGameTest(ServerLevel level, int cellX, int cellZ, Runnable afterSnapshot) {
        Set<Long> cells = Set.of(DungeonSavedData.packCell(cellX, cellZ));
        ResetState reset = createState(level, cells, null,
                new DungeonSavedData.ReturnLocation("minecraft:overworld", 0.5D, 64.0D, 0.5D, 0.0F, 0.0F),
                List.of());
        if (afterSnapshot != null) afterSnapshot.run();
        for (int attempt = 0; attempt < 64 && reset.chunkIndex < reset.chunks.size(); attempt++)
            processChunkBudget(level, reset);
        boolean complete = reset.chunkIndex >= reset.chunks.size();
        if (complete) DungeonSavedData.get(level).removeCellStamps(reset.cellsCleared);
        return complete;
    }

    static int processCellClearForGameTest(ServerLevel level, int cellX, int cellZ) {
        Set<Long> cells = Set.of(DungeonSavedData.packCell(cellX, cellZ));
        ResetState reset = createState(level, cells, null,
                new DungeonSavedData.ReturnLocation("minecraft:overworld", 0.5D, 64.0D, 0.5D, 0.0F, 0.0F),
                List.of());
        processChunkBudget(level, reset);
        return reset.processedChunks;
    }

    private static void applyNausea(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, NAUSEA_DURATION_TICKS, 0, false, false, true));
    }
    private static void syncHud(ServerPlayer player, ResetState reset, boolean visible) {
        if (visible) DungeonProgressionService.syncResetHud(player, reset.processedChunks, reset.chunks.size());
        else DungeonProgressionService.hideHud(player);
    }
    private static void finish(ServerLevel level, ResetState reset) {
        ServerPlayer player = reset.player;
        if (player != null && player.isAlive() && player.level() == level) {
            syncHud(player, reset, false);
            try {
                ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, Identifier.parse(reset.destination.dimension()));
                ServerLevel destinationLevel = level.getServer().getLevel(key);
                if (destinationLevel == null || !player.teleportTo(destinationLevel, reset.destination.x(), reset.destination.y(),
                        reset.destination.z(), Set.of(), reset.destination.yaw(), reset.destination.pitch(), true)) {
                    // Keep the reset active and the Barrier boundary in place; retry the return next tick.
                    syncHud(player, reset, true);
                    return;
                }
                DungeonSavedData.get(level).removeReturnLocation(player.getUUID());
                player.removeEffect(MobEffects.NAUSEA);
            } catch (IllegalArgumentException ignored) {
                // Keep the player at the safe Dungeon spawn and retry while the saved dimension is unavailable.
                syncHud(player, reset, true);
                return;
            }
        }


        // Barrier removal happens only after the player has safely returned (or has disconnected).
        removeBarrierBoundary(level, reset.barrierPositions);
        ACTIVE.remove(level);

        // Retire only cells whose complete chunk footprint was actually cleared. Unloaded
        // cells keep their stale stamps and will be regenerated lazily on a future chunk load.
        DungeonSavedData saved = DungeonSavedData.get(level);
        boolean occupied = level.getServer().getPlayerList().getPlayers().stream()
                .anyMatch(candidate -> candidate.level().dimension().equals(DungeonDimensions.DUNGEON));
        saved.setSessionOccupied(occupied);
        DungeonGenerationQueue.finishResetAfterClear(level, saved);
        // Requeue stale stamped cells before retiring the stamps cleared by this reset.
        if (!occupied) DungeonGenerationQueue.resetForSession(level, saved);
        saved.removeCellStamps(reset.cellsCleared);
    }
    static void onDisconnect(ServerPlayer player) {
        if (player == null) return;
        for (ResetState reset : ACTIVE.values()) {
            if (reset.player != null && reset.player.getUUID().equals(player.getUUID())) reset.player = null;
        }
    }
    private static List<BlockPos> placeBarrierBoundary(ServerLevel level) {
        List<BlockPos> placed = new ArrayList<>();
        for (int y = 64; y <= 66; y++) {
            for (int offset = -SPAWN_CORE_BARRIER_RADIUS; offset <= SPAWN_CORE_BARRIER_RADIUS; offset++) {
                placeBarrierIfAir(level, new BlockPos(offset, y, -SPAWN_CORE_BARRIER_RADIUS), placed);
                placeBarrierIfAir(level, new BlockPos(offset, y, SPAWN_CORE_BARRIER_RADIUS), placed);
                placeBarrierIfAir(level, new BlockPos(-SPAWN_CORE_BARRIER_RADIUS, y, offset), placed);
                placeBarrierIfAir(level, new BlockPos(SPAWN_CORE_BARRIER_RADIUS, y, offset), placed);
            }
        }
        return placed;
    }

    private static void placeBarrierIfAir(ServerLevel level, BlockPos pos, List<BlockPos> placed) {
        if (level.getBlockState(pos).isAir()) {
            level.setBlock(pos, Blocks.BARRIER.defaultBlockState(), 3);
            placed.add(pos.immutable());
        }
    }

    private static void removeBarrierBoundary(ServerLevel level, List<BlockPos> positions) {
        for (BlockPos pos : positions) {
            if (level.getBlockState(pos).is(Blocks.BARRIER)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }

    static List<BlockPos> placeBarrierBoundaryForGameTest(ServerLevel level) { return placeBarrierBoundary(level); }
    static void removeBarrierBoundaryForGameTest(ServerLevel level, List<BlockPos> positions) { removeBarrierBoundary(level, positions); }
    static int barrierRadiusForGameTest() { return SPAWN_CORE_BARRIER_RADIUS; }
    static boolean chunkReadyForResetForGameTest(boolean loaded) { return loaded; }
    static int clearBudgetForGameTest() { return BLOCK_POSITIONS_PER_TICK; }
    static int entityDiscardBudgetForGameTest() { return ENTITY_DISCARDS_PER_TICK; }
    static boolean isResetting(ServerLevel level) { return ACTIVE.containsKey(level); }
    static void tickForGameTest(MinecraftServer server) { tick(server); }
    static boolean isResettingForGameTest(ServerLevel level) { return isResetting(level); }
}
