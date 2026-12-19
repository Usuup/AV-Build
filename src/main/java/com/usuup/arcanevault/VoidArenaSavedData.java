package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Per-dimension persistent state for the one-time Void Arena build and
 * the temporary administrator visit/return workflow.
 */
public final class VoidArenaSavedData extends SavedData {
    public record ReturnLocation(
            String dimension,
            double x,
            double y,
            double z,
            float yaw,
            float pitch
    ) {
        private static final Codec<ReturnLocation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("dimension").forGetter(ReturnLocation::dimension),
                Codec.DOUBLE.fieldOf("x").forGetter(ReturnLocation::x),
                Codec.DOUBLE.fieldOf("y").forGetter(ReturnLocation::y),
                Codec.DOUBLE.fieldOf("z").forGetter(ReturnLocation::z),
                Codec.FLOAT.fieldOf("yaw").forGetter(ReturnLocation::yaw),
                Codec.FLOAT.fieldOf("pitch").forGetter(ReturnLocation::pitch)
        ).apply(instance, ReturnLocation::new));
    }

    private static final Codec<VoidArenaSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("arena_generated", false).forGetter(data -> data.arenaGenerated),
            Codec.unboundedMap(Codec.STRING, ReturnLocation.CODEC)
                    .optionalFieldOf("return_locations", Map.of())
                    .forGetter(data -> Map.copyOf(data.returnLocations)),
            Codec.BOOL.optionalFieldOf("fortress_lanterns_placed", false)
                    .forGetter(data -> data.fortressLanternsPlaced)
    ).apply(instance, VoidArenaSavedData::new));

    public static final SavedDataType<VoidArenaSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "void_arena_state"),
            VoidArenaSavedData::new,
            CODEC,
            null
    );

    private boolean arenaGenerated;
    private boolean fortressLanternsPlaced;
    private final Map<String, ReturnLocation> returnLocations = new HashMap<>();

    public VoidArenaSavedData() {
        this(false, Map.of(), false);
    }

    private VoidArenaSavedData(boolean generated, Map<String, ReturnLocation> locations, boolean lanternsPlaced) {
        arenaGenerated = generated;
        fortressLanternsPlaced = lanternsPlaced;
        if (locations != null) returnLocations.putAll(locations);
    }

    public static VoidArenaSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean isArenaGenerated() {
        return arenaGenerated;
    }

    public boolean areFortressLanternsPlaced() { return fortressLanternsPlaced; }

    public void markFortressLanternsPlaced() {
        if (!fortressLanternsPlaced) {
            fortressLanternsPlaced = true;
            setDirty();
        }
    }

    public void markArenaGenerated() {
        if (!arenaGenerated) {
            arenaGenerated = true;
            setDirty();
        }
    }

    public ReturnLocation getReturnLocation(UUID playerId) {
        return playerId == null ? null : returnLocations.get(playerId.toString());
    }

    public boolean hasReturnLocation(UUID playerId) {
        return getReturnLocation(playerId) != null;
    }

    public void putReturnLocation(UUID playerId, ReturnLocation location) {
        if (playerId == null || location == null) return;
        returnLocations.put(playerId.toString(), location);
        setDirty();
    }

    public ReturnLocation removeReturnLocation(UUID playerId) {
        if (playerId == null) return null;
        ReturnLocation removed = returnLocations.remove(playerId.toString());
        if (removed != null) setDirty();
        return removed;
    }
}
