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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.Container;
import net.minecraft.world.phys.AABB;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
/** Last-player exit flow: safe spawn, visible reset, then return to the saved dimension. */
public final class DungeonResetService {
    private static final int BLOCK_POSITIONS_PER_TICK = 4096;
    private static final int HUD_SYNC_INTERVAL_TICKS = 1;
    private static final int NAUSEA_REFRESH_INTERVAL_TICKS = 100;
    private static final int NAUSEA_DURATION_TICKS = 220;
    private static final Map<ServerLevel, ResetState> ACTIVE = new java.util.WeakHashMap<>();
    private record CellSlice(int minX, int minZ, int width, int depth) {
        int size() { return width * depth * DungeonGenerator.ROOM_HEIGHT; }
    }
    private static final class ChunkTask {
        final int x, z;
        final List<CellSlice> slices = new ArrayList<>();
        int sliceIndex, positionIndex, totalPositions;
        boolean entitiesCleared;
        ChunkTask(int x, int z) { this.x = x; this.z = z; }
    }
    private static final class ResetState {
        final List<ChunkTask> chunks;
        final int totalBlocks;
        final DungeonSavedData.ReturnLocation destination;
        ServerPlayer player;
        int chunkIndex, processedChunks, processedBlocks, elapsedTicks;
        ResetState(List<ChunkTask> chunks, int totalBlocks, ServerPlayer player, DungeonSavedData.ReturnLocation destination) {
            this.chunks = chunks; this.totalBlocks = totalBlocks; this.player = player; this.destination = destination;
        }
    }
    private DungeonResetService() { }
    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(DungeonResetHudSyncPayload.TYPE, DungeonResetHudSyncPayload.CODEC);
        ServerTickEvents.END_SERVER_TICK.register(DungeonResetService::tick);
    }
    static boolean beginLastPlayerExit(ServerLevel level, ServerPlayer player, DungeonSavedData.ReturnLocation destination) {
        if (ACTIVE.containsKey(level) || player == null || destination == null || !DungeonGenerator.ensureStaticSpawnRoom(level)) return false;
        BlockPos spawn = new BlockPos(0, 64, 0);
        if (!level.getBlockState(spawn.below()).isSolidRender() || !level.getBlockState(spawn).isAir()
                || !level.getBlockState(spawn.above()).isAir()) return false;
        DungeonSavedData saved = DungeonSavedData.get(level);
        saved.setSessionOccupied(true);
        saved.advanceSession();
        if (!player.teleportTo(level, 0.5D, 64.0D, 0.5D, Set.of(), player.getYRot(), player.getXRot(), true)) return false;
        Set<Long> cells = DungeonGenerationQueue.cancelForResetAndGetCells(level);
        ResetState reset = createState(cells, player, destination);
        ACTIVE.put(level, reset);
        applyNausea(player);
        syncHud(player, reset, true);
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                "Dungeon sedang dibersihkan. Kamu akan dikembalikan setelah reset selesai."), true);
        return true;
    }
    private static ResetState createState(Set<Long> cells, ServerPlayer player, DungeonSavedData.ReturnLocation destination) {
        Map<Long, ChunkTask> tasks = new HashMap<>();
        int totalBlocks = 0;
        for (long packed : cells) {
            int cellX = DungeonSavedData.unpackCellX(packed), cellZ = DungeonSavedData.unpackCellZ(packed);
            if (cellX == 0 && cellZ == 0) continue; // permanent spawn room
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
                    CellSlice slice = new CellSlice(sliceMinX, sliceMinZ, sliceMaxX - sliceMinX + 1, sliceMaxZ - sliceMinZ + 1);
                    task.slices.add(slice);
                    task.totalPositions += slice.size();
                    totalBlocks += slice.size();
                }
            }
        }
        List<ChunkTask> ordered = new ArrayList<>(tasks.values());
        ordered.sort(Comparator.comparingLong(task -> (long) task.x * task.x + (long) task.z * task.z));
        return new ResetState(ordered, totalBlocks, player, destination);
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
        int budget = BLOCK_POSITIONS_PER_TICK;
        while (budget > 0 && reset.chunkIndex < reset.chunks.size()) {
            ChunkTask task = reset.chunks.get(reset.chunkIndex);
            if (!level.getChunkSource().hasChunk(task.x, task.z)) {
                reset.processedBlocks += task.totalPositions;
                reset.processedChunks++;
                reset.chunkIndex++;
                continue;
            }
            if (!task.entitiesCleared) {
                discardChunkEntities(level, task.x, task.z);
                task.entitiesCleared = true;
            }
            while (budget > 0 && task.sliceIndex < task.slices.size()) {
                CellSlice slice = task.slices.get(task.sliceIndex);
                int sliceSize = slice.size();
                if (task.positionIndex >= sliceSize) { task.sliceIndex++; task.positionIndex = 0; continue; }
                int plane = slice.width() * slice.depth();
                int x = slice.minX() + task.positionIndex % slice.width();
                int z = slice.minZ() + (task.positionIndex / slice.width()) % slice.depth();
                int y = DungeonGenerator.GRID_ORIGIN.getY() + task.positionIndex / plane;
                task.positionIndex++;
                BlockPos pos = new BlockPos(x, y, z);
                BlockEntity blockEntity = level.getBlockEntity(pos);
                if (blockEntity instanceof Container container) container.clearContent();
                if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                reset.processedBlocks++;
                budget--;
            }
            if (task.sliceIndex >= task.slices.size()) { reset.processedChunks++; reset.chunkIndex++; }
        }
    }
    private static void discardChunkEntities(ServerLevel level, int chunkX, int chunkZ) {
        AABB area = new AABB(chunkX * 16.0D, DungeonGenerator.GRID_ORIGIN.getY(), chunkZ * 16.0D,
                chunkX * 16.0D + 16.0D, DungeonGenerator.GRID_ORIGIN.getY() + DungeonGenerator.ROOM_HEIGHT,
                chunkZ * 16.0D + 16.0D);
        // Remove loose drops explicitly, then discard other non-player entities in the room slice.
        for (Entity entity : level.getEntities((Entity) null, area, candidate -> candidate instanceof ItemEntity)) entity.discard();
        for (Entity entity : level.getEntities((Entity) null, area,
                candidate -> !(candidate instanceof Player) && !(candidate instanceof ItemEntity))) entity.discard();
    }

    static void discardChunkEntitiesForGameTest(ServerLevel level, int chunkX, int chunkZ) {
        discardChunkEntities(level, chunkX, chunkZ);
    }

    private static void applyNausea(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, NAUSEA_DURATION_TICKS, 0, false, false, true));
    }
    private static void syncHud(ServerPlayer player, ResetState reset, boolean visible) {
        ServerPlayNetworking.send(player, new DungeonResetHudSyncPayload(visible, reset.processedChunks, reset.chunks.size()));
    }
    private static void finish(ServerLevel level, ResetState reset) {
        ACTIVE.remove(level);
        DungeonGenerationQueue.finishReset(level);
        ServerPlayer player = reset.player;
        if (player != null && player.isAlive() && player.level() == level) {
            syncHud(player, reset, false);
            player.removeEffect(MobEffects.NAUSEA);
            try {
                ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, Identifier.parse(reset.destination.dimension()));
                ServerLevel destinationLevel = level.getServer().getLevel(key);
                if (destinationLevel != null && player.teleportTo(destinationLevel, reset.destination.x(), reset.destination.y(),
                        reset.destination.z(), Set.of(), reset.destination.yaw(), reset.destination.pitch(), true)) {
                    DungeonSavedData.get(level).removeReturnLocation(player.getUUID());
                }
            } catch (IllegalArgumentException ignored) {
                // Keep the player at the safe Dungeon spawn if the saved dimension key became invalid.
            }
        }

        // Count after the return teleport so the already-advanced reset session is not advanced twice.
        DungeonSavedData saved = DungeonSavedData.get(level);
        boolean occupied = level.getServer().getPlayerList().getPlayers().stream()
                .anyMatch(candidate -> candidate.isAlive() && candidate.level().dimension().equals(DungeonDimensions.DUNGEON));
        saved.setSessionOccupied(occupied);
        DungeonGenerationQueue.resetForSession(level, saved);
    }
    static void onDisconnect(ServerPlayer player) {
        if (player == null) return;
        for (ResetState reset : ACTIVE.values()) {
            if (reset.player != null && reset.player.getUUID().equals(player.getUUID())) reset.player = null;
        }
    }
    static boolean isResetting(ServerLevel level) { return ACTIVE.containsKey(level); }
    static boolean isResettingForGameTest(ServerLevel level) { return isResetting(level); }
}
