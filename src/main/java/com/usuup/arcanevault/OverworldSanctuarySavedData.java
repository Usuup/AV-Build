package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;

public final class OverworldSanctuarySavedData extends SavedData {
    public record Location(int x, int y, int z) {
        private static final Codec<Location> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("x").forGetter(Location::x),
                Codec.INT.fieldOf("y").forGetter(Location::y),
                Codec.INT.fieldOf("z").forGetter(Location::z)
        ).apply(i, Location::new));
    }

    private static final Codec<OverworldSanctuarySavedData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.list(Location.CODEC).optionalFieldOf("locations", List.of()).forGetter(d -> d.locations)
    ).apply(i, OverworldSanctuarySavedData::new));

    public static final SavedDataType<OverworldSanctuarySavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "overworld_sanctuaries"),
            OverworldSanctuarySavedData::new, CODEC, null);

    private final List<Location> locations = new ArrayList<>();

    public OverworldSanctuarySavedData() {
    }

    private OverworldSanctuarySavedData(List<Location> savedLocations) {
        if (savedLocations != null) locations.addAll(savedLocations);
    }

    public static OverworldSanctuarySavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public List<Location> getLocations() {
        return List.copyOf(locations);
    }

    public boolean addLocation(int x, int y, int z) {
        Location location = new Location(x, y, z);
        if (locations.contains(location)) return false;
        locations.add(location);
        setDirty();
        return true;
    }
}
