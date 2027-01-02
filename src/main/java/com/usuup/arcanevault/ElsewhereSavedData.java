package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Persistent per-chunk completion markers for Elsewhere terrain replication. */
public final class ElsewhereSavedData extends SavedData {
    public static final SavedDataType<ElsewhereSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "elsewhere_replication"),
            ElsewhereSavedData::new,
            Codec.LONG.listOf().xmap(ElsewhereSavedData::new, data -> new ArrayList<>(data.copiedChunks)),
            null
    );

    private final Set<Long> copiedChunks;

    public ElsewhereSavedData() {
        this(List.of());
    }

    private ElsewhereSavedData(List<Long> copiedChunks) {
        this.copiedChunks = new HashSet<>(copiedChunks);
    }

    public static ElsewhereSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean isCopied(int chunkX, int chunkZ) {
        return copiedChunks.contains(pack(chunkX, chunkZ));
    }

    public int countCopiedInRegion(int centerX, int centerZ) {
        int count = 0;
        for (int dz = -8; dz <= 8; dz++) {
            for (int dx = -8; dx <= 8; dx++) {
                if (isCopied(centerX + dx, centerZ + dz)) count++;
            }
        }
        return count;
    }

    public int totalCopied() {
        return copiedChunks.size();
    }

    public void clearAll() {
        if (!copiedChunks.isEmpty()) {
            copiedChunks.clear();
            setDirty();
        }
    }

    public void markCopied(int chunkX, int chunkZ) {
        if (copiedChunks.add(pack(chunkX, chunkZ))) {
            setDirty();
        }
    }

    private static long pack(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }
}
