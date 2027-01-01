package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Persistent, coalesced one-way block updates from the Overworld to Elsewhere. */
public final class ElsewhereDeltaSavedData extends SavedData {
    private static final SavedDataType<ElsewhereDeltaSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "elsewhere_delta_sync"),
            ElsewhereDeltaSavedData::new,
            Codec.LONG.listOf().xmap(ElsewhereDeltaSavedData::new,
                    data -> new ArrayList<>(data.pendingPositions)),
            null
    );

    private final Set<Long> pendingPositions = new LinkedHashSet<>();

    public ElsewhereDeltaSavedData() {}

    private ElsewhereDeltaSavedData(List<Long> positions) {
        pendingPositions.addAll(positions);
    }

    public static ElsewhereDeltaSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public void enqueue(BlockPos pos) {
        if (pendingPositions.add(pos.asLong())) setDirty();
    }

    public boolean contains(BlockPos pos) {
        return pendingPositions.contains(pos.asLong());
    }

    public int pendingCount() {
        return pendingPositions.size();
    }

    public List<Long> pendingPositions(int limit) {
        List<Long> result = new ArrayList<>(Math.min(limit, pendingPositions.size()));
        for (long packed : pendingPositions) {
            if (result.size() >= limit) break;
            result.add(packed);
        }
        return result;
    }

    public List<Long> pendingPositionsInChunk(int chunkX, int chunkZ, int limit) {
        List<Long> result = new ArrayList<>(Math.min(limit, pendingPositions.size()));
        for (long packed : pendingPositions) {
            BlockPos pos = BlockPos.of(packed);
            if ((pos.getX() >> 4) != chunkX || (pos.getZ() >> 4) != chunkZ) continue;
            result.add(packed);
            if (result.size() >= limit) break;
        }
        return result;
    }

    public void remove(long packedPos) {
        if (pendingPositions.remove(packedPos)) setDirty();
    }

    /** Moves unavailable work to the tail so loaded chunks cannot be starved. */
    public void rotate(long packedPos) {
        if (pendingPositions.remove(packedPos)) pendingPositions.add(packedPos);
    }

    public List<Long> encode() {
        return new ArrayList<>(pendingPositions);
    }

    public static ElsewhereDeltaSavedData fromEncoded(List<Long> positions) {
        return new ElsewhereDeltaSavedData(positions);
    }
}
