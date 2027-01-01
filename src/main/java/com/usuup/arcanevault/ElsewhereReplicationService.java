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
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Copies the Overworld's 16x16 chunk square around a Ruin into the same
 * coordinates in Elsewhere. One chunk is processed per server tick so the
 * first visit does not synchronously freeze the server for the whole region.
 */
public final class ElsewhereReplicationService {
    private static final int REGION_SIZE = 16;
    private static final int NEGATIVE_RADIUS = 8;
    private static final LinkedHashMap<Long, CopyJob> JOBS = new LinkedHashMap<>();

    private ElsewhereReplicationService() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(ElsewhereReplicationService::tick);
    }

    public static void requestEntry(ServerPlayer player, BlockPos ruinPos) {
        if (!player.level().dimension().equals(Level.OVERWORLD)) {
            return;
        }

        MinecraftServer server = player.level().getServer();
        ServerLevel elsewhere = server.getLevel(ElsewhereContent.ELSEWHERE_KEY);
        if (elsewhere == null) {
            player.sendSystemMessage(Component.literal("Elsewhere is unavailable on this server."), true);
            return;
        }

        ChunkPos center = new ChunkPos(ruinPos.getX() >> 4, ruinPos.getZ() >> 4);
        ElsewhereSavedData saved = ElsewhereSavedData.get(server);
        if (isRegionCopied(saved, center)) {
            teleportIntoElsewhere(player, elsewhere, ruinPos);
            return;
        }

        long key = pack(center.x(), center.z());
        CopyJob job = JOBS.computeIfAbsent(key, ignored -> new CopyJob(center, ruinPos));
        job.players.add(player);
        player.sendSystemMessage(Component.literal("Preparing Elsewhere..."), true);
    }

    private static void tick(MinecraftServer server) {
        if (JOBS.isEmpty()) {
            return;
        }

        Map.Entry<Long, CopyJob> first = JOBS.entrySet().iterator().next();
        CopyJob job = first.getValue();
        ElsewhereSavedData saved = ElsewhereSavedData.get(server);
        ServerLevel overworld = server.overworld();
        ServerLevel elsewhere = server.getLevel(ElsewhereContent.ELSEWHERE_KEY);
        if (elsewhere == null) {
            failJob(first.getKey(), job, "Elsewhere dimension is unavailable.");
            return;
        }

        while (job.cursor < REGION_SIZE * REGION_SIZE) {
            int offsetX = job.cursor % REGION_SIZE;
            int offsetZ = job.cursor / REGION_SIZE;
            int chunkX = job.center.x() - NEGATIVE_RADIUS + offsetX;
            int chunkZ = job.center.z() - NEGATIVE_RADIUS + offsetZ;
            if (saved.isCopied(chunkX, chunkZ)) {
                job.cursor++;
                continue;
            }

            try {
                copyChunk(overworld, elsewhere, chunkX, chunkZ);
                saved.markCopied(chunkX, chunkZ);
                job.cursor++;
            } catch (RuntimeException exception) {
                ArcaneVault.LOGGER.error("Failed to replicate Elsewhere chunk ({}, {}).", chunkX, chunkZ, exception);
                failJob(first.getKey(), job, "Elsewhere could not copy the surrounding terrain. Try again later.");
                return;
            }
            break; // At most one previously uncopied chunk per server tick.
        }

        if (job.cursor >= REGION_SIZE * REGION_SIZE) {
            JOBS.remove(first.getKey());
            for (ServerPlayer player : job.players) {
                if (!player.isRemoved() && player.level().dimension().equals(Level.OVERWORLD)) {
                    teleportIntoElsewhere(player, elsewhere, job.ruinPos);
                }
            }
        }
    }

    static void copyChunk(ServerLevel source, ServerLevel destination, int chunkX, int chunkZ) {
        LevelChunk sourceChunk = (LevelChunk) source.getChunkSource().getChunk(
                chunkX, chunkZ, ChunkStatus.FULL, true
        );
        LevelChunk destinationChunk = (LevelChunk) destination.getChunkSource().getChunk(
                chunkX, chunkZ, ChunkStatus.FULL, true
        );

        LevelChunkSection[] sourceSections = sourceChunk.getSections();
        LevelChunkSection[] destinationSections = destinationChunk.getSections();
        if (sourceSections.length != destinationSections.length) {
            throw new IllegalStateException("Source and Elsewhere dimension heights do not match.");
        }

        // Never swap/copy LevelChunkSection internals: Lithium keeps random-tick
        // tracking arrays attached to each destination section. Populate through
        // the public setter so vanilla and Lithium section bookkeeping stays valid.
        // Block entities and live entities are intentionally not replicated.
        destinationChunk.clearAllBlockEntities();
        for (int sectionIndex = 0; sectionIndex < sourceSections.length; sectionIndex++) {
            LevelChunkSection sourceSection = sourceSections[sectionIndex];
            LevelChunkSection destinationSection = destinationSections[sectionIndex];
            if (sourceSection == null || destinationSection == null) {
                continue;
            }
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        destinationSection.setBlockState(x, y, z, sourceSection.getBlockState(x, y, z));
                    }
                }
            }
            destinationSection.recalcBlockCounts();
        }

        for (Map.Entry<Heightmap.Types, Heightmap> entry : sourceChunk.getHeightmaps()) {
            destinationChunk.setHeightmap(entry.getKey(), entry.getValue().getRawData().clone());
        }

        // Lighting is recalculated by the destination chunk/light engine after its sections are replaced.
        destinationChunk.setLightCorrect(false);
        destinationChunk.markUnsaved();
    }

    private static boolean isRegionCopied(ElsewhereSavedData saved, ChunkPos center) {
        for (int offsetZ = 0; offsetZ < REGION_SIZE; offsetZ++) {
            for (int offsetX = 0; offsetX < REGION_SIZE; offsetX++) {
                if (!saved.isCopied(
                        center.x() - NEGATIVE_RADIUS + offsetX,
                        center.z() - NEGATIVE_RADIUS + offsetZ
                )) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void teleportIntoElsewhere(ServerPlayer player, ServerLevel destination, BlockPos ruinPos) {
        player.teleportTo(
                destination,
                ruinPos.getX() + 0.5D,
                ruinPos.getY() + 1.0D,
                ruinPos.getZ() + 0.5D,
                Set.of(),
                player.getYRot(),
                player.getXRot(),
                false
        );
        spawnArrivalParticles(destination, ruinPos);
    }

    private static void spawnArrivalParticles(ServerLevel level, BlockPos pos) {
        level.sendParticles(
                ParticleTypes.PORTAL,
                pos.getX() + 0.5D,
                pos.getY() + 0.7D,
                pos.getZ() + 0.5D,
                36,
                0.45D,
                0.55D,
                0.45D,
                0.12D
        );
    }

    private static void failJob(long key, CopyJob job, String message) {
        JOBS.remove(key);
        for (ServerPlayer player : job.players) {
            if (!player.isRemoved()) {
                player.sendSystemMessage(Component.literal(message), true);
            }
        }
    }

    private static long pack(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }

    private static final class CopyJob {
        private final ChunkPos center;
        private final BlockPos ruinPos;
        private final Set<ServerPlayer> players = new LinkedHashSet<>();
        private int cursor;

        private CopyJob(ChunkPos center, BlockPos ruinPos) {
            this.center = center;
            this.ruinPos = ruinPos.immutable();
        }
    }
}
