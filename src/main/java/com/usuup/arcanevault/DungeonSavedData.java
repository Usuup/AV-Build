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
 * Dimension-local state for the temporary Dungeon access command.
 * Return locations survive disconnects and server restarts.
 */
public final class DungeonSavedData extends SavedData {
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

    private static final Codec<DungeonSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("arrival_platform_initialized", false)
                    .forGetter(data -> data.arrivalPlatformInitialized),
            Codec.BOOL.optionalFieldOf("rooms_generated", false)
                    .forGetter(data -> data.roomsGenerated),
            Codec.unboundedMap(Codec.STRING, ReturnLocation.CODEC)
                    .optionalFieldOf("return_locations", Map.of())
                    .forGetter(data -> Map.copyOf(data.returnLocations))
    ).apply(instance, DungeonSavedData::new));

    public static final SavedDataType<DungeonSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon_state"),
            DungeonSavedData::new,
            CODEC,
            null
    );

    private boolean arrivalPlatformInitialized;
    private boolean roomsGenerated;
    private final Map<String, ReturnLocation> returnLocations = new HashMap<>();

    public DungeonSavedData() {
        this(false, false, Map.of());
    }

    private DungeonSavedData(boolean platformInitialized, boolean generated, Map<String, ReturnLocation> locations) {
        arrivalPlatformInitialized = platformInitialized;
        roomsGenerated = generated;
        if (locations != null) returnLocations.putAll(locations);
    }

    public static DungeonSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean isArrivalPlatformInitialized() {
        return arrivalPlatformInitialized;
    }

    public boolean areRoomsGenerated() {
        return roomsGenerated;
    }

    public void markRoomsGenerated() {
        if (!roomsGenerated) {
            roomsGenerated = true;
            setDirty();
        }
    }

    public void markArrivalPlatformInitialized() {
        if (!arrivalPlatformInitialized) {
            arrivalPlatformInitialized = true;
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
