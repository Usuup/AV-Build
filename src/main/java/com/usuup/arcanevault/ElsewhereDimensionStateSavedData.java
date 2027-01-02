package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Stored inside Elsewhere's own dimension folder so deleting that folder invalidates old copy markers. */
public final class ElsewhereDimensionStateSavedData extends SavedData {
    private static final SavedDataType<ElsewhereDimensionStateSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "elsewhere_dimension_state"),
            ElsewhereDimensionStateSavedData::new,
            Codec.BOOL.xmap(ElsewhereDimensionStateSavedData::new, data -> data.initialized),
            null);
    private boolean initialized;

    public ElsewhereDimensionStateSavedData() {}
    private ElsewhereDimensionStateSavedData(boolean initialized) { this.initialized = initialized; }

    public static ElsewhereDimensionStateSavedData get(ServerLevel elsewhere) {
        return elsewhere.getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean isInitialized() { return initialized; }

    public void markInitialized() {
        if (!initialized) {
            initialized = true;
            setDirty();
        }
    }
}
