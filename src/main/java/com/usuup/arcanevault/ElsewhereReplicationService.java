package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.BlockState;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Copies the centered 17x17 region, then incrementally applies Overworld block deltas. */
public final class ElsewhereReplicationService {
    private static final int REGION_SIZE = 17;
    private static final int NEGATIVE_RADIUS = 8;
    private static final int DELTA_BLOCKS_PER_CHUNK_TICK = 64;
    private static final LinkedHashMap<Long, CopyJob> JOBS = new LinkedHashMap<>();
    private static final String LOG = "[ArcaneVault/Elsewhere]";

    private ElsewhereReplicationService() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(ElsewhereReplicationService::tick);
    }

    public static void requestEntry(ServerPlayer player, BlockPos ruinPos) {
        if (!player.level().dimension().equals(Level.OVERWORLD)) return;

        MinecraftServer server = player.level().getServer();
        ServerLevel elsewhere = server.getLevel(ElsewhereContent.ELSEWHERE_KEY);
        if (elsewhere == null) {
            ArcaneVault.LOGGER.warn("{} replication_trigger_failed reason=dimension_unavailable source_dimension={}",
                    LOG, player.level().dimension().toString());
            player.sendSystemMessage(Component.literal("Elsewhere is unavailable on this server."), true);
            return;
        }

        ChunkPos center = new ChunkPos(ruinPos.getX() >> 4, ruinPos.getZ() >> 4);
        ElsewhereSavedData saved = ElsewhereSavedData.get(server);
        // The marker lives inside the dimension folder. If that folder was deleted,
        // its marker disappears while Overworld completion markers survive; reset
        // those stale markers so the copied terrain is rebuilt instead of skipped.
        ElsewhereDimensionStateSavedData dimensionState = ElsewhereDimensionStateSavedData.get(elsewhere);
        if (!dimensionState.isInitialized()) {
            saved.clearAll();
            dimensionState.markInitialized();
            ArcaneVault.LOGGER.info("{} dimension_storage_recreated action=clear_stale_copy_markers", LOG);
        }
        int completed = saved.countCopiedInRegion(center.x(), center.z());
        int pending = 289 - completed;
        ArcaneVault.LOGGER.info("{} replication_trigger=portal center=({}, {}) dx=[-8..8] dz=[-8..8] target=289 pending={} completed={} source_dimension={}",
                LOG, center.x(), center.z(), pending, completed, player.level().dimension().toString());

        if (completed == 289) {
            teleportIntoElsewhere(player, elsewhere, ruinPos);
            return;
        }

        long key = pack(center.x(), center.z());
        CopyJob job = JOBS.computeIfAbsent(key, ignored -> new CopyJob(center, ruinPos));
        job.players.add(player);
        player.sendSystemMessage(Component.literal("Preparing Elsewhere..."), true);
    }

    /** Called by LevelChunk after a successful source-world block mutation. */
    public static void onOverworldBlockChanged(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel source) || !source.dimension().equals(Level.OVERWORLD)) return;
        MinecraftServer server = source.getServer();
        if (server == null) return;

        int chunkX = pos.getX() >> 4;
        int chunkZ = pos.getZ() >> 4;
        if (!ElsewhereSavedData.get(server).isCopied(chunkX, chunkZ)) return;

        ElsewhereDeltaSavedData.get(server).enqueue(pos.immutable());
    }

    /** Reconcile an owned Elsewhere block with the latest source state after its removal. */
    public static void onElsewherePlayerBlockRemoved(ServerLevel elsewhere, BlockPos pos) {
        if (!elsewhere.dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) return;
        MinecraftServer server = elsewhere.getServer();
        if (server == null) return;
        int chunkX = pos.getX() >> 4;
        int chunkZ = pos.getZ() >> 4;
        if (!ElsewhereSavedData.get(server).isCopied(chunkX, chunkZ)) return;
        ElsewhereDeltaSavedData.get(server).enqueue(pos.immutable());
    }

    private static void tick(MinecraftServer server) {
        processPendingDeltaSync(server);
        if (JOBS.isEmpty()) return;

        Map.Entry<Long, CopyJob> first = JOBS.entrySet().iterator().next();
        CopyJob job = first.getValue();
        ElsewhereSavedData saved = ElsewhereSavedData.get(server);
        ServerLevel overworld = server.overworld();
        ServerLevel elsewhere = server.getLevel(ElsewhereContent.ELSEWHERE_KEY);
        if (elsewhere == null) {
            finishJob(first.getKey(), job, saved, "DIMENSION_UNAVAILABLE");
            return;
        }

        while (job.cursor < REGION_SIZE * REGION_SIZE) {
            int dx = job.cursor % REGION_SIZE - NEGATIVE_RADIUS;
            int dz = job.cursor / REGION_SIZE - NEGATIVE_RADIUS;
            int chunkX = job.center.x() + dx;
            int chunkZ = job.center.z() + dz;
            if (saved.isCopied(chunkX, chunkZ)) {
                job.cursor++;
                continue;
            }

            ChunkCopyStats stats = copyChunk(overworld, elsewhere, chunkX, chunkZ);
            if (stats == null) break;
            saved.markCopied(chunkX, chunkZ);
            int completed = saved.countCopiedInRegion(job.center.x(), job.center.z());
            if (completed == 1 || completed == 289 || completed % 32 == 0) {
                ArcaneVault.LOGGER.info("{} chunk_copied chunk=({}, {}) progress={}/289 sections_recalculated={} block_entities_created_empty={} live_entities_ignored=not_copied biome_before={} biome_after={}",
                        LOG, chunkX, chunkZ, completed, stats.sectionsRecalculated,
                        stats.blockEntitiesCreatedEmpty, stats.biomeBefore, stats.biomeAfter);
            }
            job.cursor++;
            break;
        }

        if (job.cursor >= REGION_SIZE * REGION_SIZE) {
            finishJob(first.getKey(), job, saved, "QUEUE_DRAINED");
            for (ServerPlayer player : job.players) {
                if (!player.isRemoved() && player.level().dimension().equals(Level.OVERWORLD)) {
                    teleportIntoElsewhere(player, elsewhere, job.ruinPos);
                }
            }
        }
    }

    /**
     * Processes at most one already-loaded Elsewhere chunk per tick. Its matching
     * Overworld source chunk may be loaded on demand, but no Elsewhere chunk is force-loaded.
     */
    static void processPendingDeltaSync(MinecraftServer server) {
        ServerLevel elsewhere = server.getLevel(ElsewhereContent.ELSEWHERE_KEY);
        if (elsewhere == null) return;

        ElsewhereSavedData copied = ElsewhereSavedData.get(server);
        ElsewhereDeltaSavedData deltas = ElsewhereDeltaSavedData.get(server);
        for (long packed : deltas.pendingPositions(256)) {
            BlockPos firstPos = BlockPos.of(packed);
            int chunkX = firstPos.getX() >> 4;
            int chunkZ = firstPos.getZ() >> 4;

            if (!copied.isCopied(chunkX, chunkZ)) {
                deltas.remove(packed);
                continue;
            }

            LevelChunk destinationChunk = (LevelChunk) elsewhere.getChunkSource().getChunk(
                    chunkX, chunkZ, ChunkStatus.FULL, false
            );
            if (destinationChunk == null) {
                deltas.rotate(packed);
                continue;
            }

            LevelChunk sourceChunk = (LevelChunk) server.overworld().getChunkSource().getChunk(
                    chunkX, chunkZ, ChunkStatus.FULL, true
            );
            if (sourceChunk == null) {
                deltas.rotate(packed);
                continue;
            }

            for (long chunkPosition : deltas.pendingPositionsInChunk(
                    chunkX, chunkZ, DELTA_BLOCKS_PER_CHUNK_TICK)) {
                BlockPos pos = BlockPos.of(chunkPosition);
                BlockState destinationState = destinationChunk.getBlockState(pos);

                // Elsewhere player builds and the replicated Ruin always win conflicts.
                if (ElsewhereProtectionService.isPlayerOwned(server, pos)
                        || destinationState.is(ElsewhereContent.RUIN)) {
                    deltas.remove(chunkPosition);
                    continue;
                }

                BlockState sourceState = sourceChunk.getBlockState(pos);
                if (!sourceState.equals(destinationState)) {
                    // Only the block state crosses dimensions; BlockEntity data never does.
                    elsewhere.setBlock(pos, sourceState, 3);
                }
                deltas.remove(chunkPosition);
            }
            destinationChunk.markUnsaved();
            return;
        }
    }

    static ChunkCopyStats copyChunk(ServerLevel source, ServerLevel destination, int chunkX, int chunkZ) {
        LevelChunk sourceChunk = (LevelChunk) source.getChunkSource().getChunk(
                chunkX, chunkZ, ChunkStatus.FULL, false
        );
        if (sourceChunk == null) {
            ArcaneVault.LOGGER.warn("{} source_chunk_not_full chunk=({}, {}) status=unavailable expected=FULL action=requeue_not_skip",
                    LOG, chunkX, chunkZ);
            return null;
        }

        LevelChunk destinationChunk = (LevelChunk) destination.getChunkSource().getChunk(
                chunkX, chunkZ, ChunkStatus.FULL, true
        );
        String biomeBefore = biomeAt(destination, chunkX, chunkZ);
        LevelChunkSection[] sourceSections = sourceChunk.getSections();
        LevelChunkSection[] destinationSections = destinationChunk.getSections();
        if (sourceSections.length != destinationSections.length) {
            throw new IllegalStateException("Source and Elsewhere dimension heights do not match.");
        }

        destinationChunk.clearAllBlockEntities();
        int sectionsRecalculated = 0;
        int blockEntitiesCreatedEmpty = 0;
        for (int sectionIndex = 0; sectionIndex < sourceSections.length; sectionIndex++) {
            LevelChunkSection sourceSection = sourceSections[sectionIndex];
            LevelChunkSection destinationSection = destinationSections[sectionIndex];
            if (sourceSection == null || destinationSection == null) continue;

            int sectionY = sourceChunk.getMinSectionY() + sectionIndex;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState state = sourceSection.getBlockState(x, y, z);
                        destinationSection.setBlockState(x, y, z, state);
                        if (state.hasBlockEntity()) {
                            BlockPos blockPos = new BlockPos((chunkX << 4) + x,
                                    (sectionY << 4) + y, (chunkZ << 4) + z);
                            BlockEntity blockEntity = destinationChunk.getBlockEntity(
                                    blockPos, LevelChunk.EntityCreationType.IMMEDIATE);
                            if (blockEntity != null) blockEntitiesCreatedEmpty++;
                        }
                    }
                }
            }
            destinationSection.recalcBlockCounts();
            sectionsRecalculated++;
        }

        for (Map.Entry<Heightmap.Types, Heightmap> entry : sourceChunk.getHeightmaps()) {
            destinationChunk.setHeightmap(entry.getKey(), entry.getValue().getRawData().clone());
        }
        destinationChunk.setLightCorrect(false);
        destinationChunk.markUnsaved();

        String biomeAfter = biomeAt(destination, chunkX, chunkZ);
        if (!"minecraft:basalt_deltas".equals(biomeAfter)) {
            ArcaneVault.LOGGER.warn("{} biome_mismatch chunk=({}, {}) before={} after={} expected=minecraft:basalt_deltas",
                    LOG, chunkX, chunkZ, biomeBefore, biomeAfter);
        }
        return new ChunkCopyStats(sectionsRecalculated, blockEntitiesCreatedEmpty, biomeBefore, biomeAfter);
    }

    private static String biomeAt(ServerLevel level, int chunkX, int chunkZ) {
        return level.getBiome(new BlockPos((chunkX << 4) + 8, 64, (chunkZ << 4) + 8))
                .unwrapKey().map(key -> key.identifier().toString()).orElse("unregistered");
    }

    private static void finishJob(long key, CopyJob job, ElsewhereSavedData saved, String reason) {
        JOBS.remove(key);
        int completed = saved.countCopiedInRegion(job.center.x(), job.center.z());
        int pending = 289 - completed;
        long durationMs = (System.nanoTime() - job.startedAtNanos) / 1_000_000L;
        String status = completed == 289 && pending == 0 ? "OK" : "BELUM_LENGKAP";
        if ("OK".equals(status)) {
            ArcaneVault.LOGGER.info("{} replication_summary selesai={}/289 pending_tersisa={} durasi_ms={} status={} reason={}",
                    LOG, completed, pending, durationMs, status, reason);
        } else {
            ArcaneVault.LOGGER.warn("{} replication_summary selesai={}/289 pending_tersisa={} durasi_ms={} status={} reason={}",
                    LOG, completed, pending, durationMs, status, reason);
        }
    }

    private static void teleportIntoElsewhere(ServerPlayer player, ServerLevel destination, BlockPos ruinPos) {
        ElsewhereProtectionService.onPlayerEntered(player, ruinPos);
        player.teleportTo(destination, ruinPos.getX() + 0.5D, ruinPos.getY() + 1.0D,
                ruinPos.getZ() + 0.5D, Set.of(), player.getYRot(), player.getXRot(), false);
        spawnArrivalParticles(destination, ruinPos);
    }

    private static void spawnArrivalParticles(ServerLevel level, BlockPos pos) {
        level.sendParticles(ParticleTypes.PORTAL, pos.getX() + 0.5D, pos.getY() + 0.7D,
                pos.getZ() + 0.5D, 36, 0.45D, 0.55D, 0.45D, 0.12D);
    }

    private static long pack(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }

    record ChunkCopyStats(int sectionsRecalculated, int blockEntitiesCreatedEmpty,
                          String biomeBefore, String biomeAfter) {}

    private static final class CopyJob {
        private final ChunkPos center;
        private final BlockPos ruinPos;
        private final Set<ServerPlayer> players = new LinkedHashSet<>();
        private int cursor;
        private final long startedAtNanos = System.nanoTime();

        private CopyJob(ChunkPos center, BlockPos ruinPos) {
            this.center = center;
            this.ruinPos = ruinPos.immutable();
        }
    }
}
