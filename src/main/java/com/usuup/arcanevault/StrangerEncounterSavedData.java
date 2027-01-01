package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Persists active boss ownership so unloaded chunks cannot permit duplicate summons. */
public final class StrangerEncounterSavedData extends SavedData {
    private static final Codec<Map<String, String>> CODEC = Codec.unboundedMap(Codec.STRING, Codec.STRING);
    private static final SavedDataType<StrangerEncounterSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "stranger_encounters"),
            StrangerEncounterSavedData::new,
            CODEC.xmap(StrangerEncounterSavedData::new, StrangerEncounterSavedData::encode),
            null
    );

    private final Map<UUID, UUID> activeBosses = new LinkedHashMap<>();

    public StrangerEncounterSavedData() {}

    private StrangerEncounterSavedData(Map<String, String> encoded) {
        encoded.forEach((summoner, boss) -> {
            try {
                activeBosses.put(UUID.fromString(summoner), UUID.fromString(boss));
            } catch (IllegalArgumentException ignored) {
                // Ignore malformed entries rather than blocking every future encounter.
            }
        });
    }

    public static StrangerEncounterSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean hasActive(UUID summoner) {
        return activeBosses.containsKey(summoner);
    }

    public UUID activeBoss(UUID summoner) {
        return activeBosses.get(summoner);
    }

    public void register(UUID summoner, UUID boss) {
        activeBosses.put(summoner, boss);
        setDirty();
    }

    public void clear(UUID summoner, UUID boss) {
        if (boss.equals(activeBosses.get(summoner))) {
            activeBosses.remove(summoner);
            setDirty();
        }
    }

    public Map<String, String> encode() {
        Map<String, String> encoded = new LinkedHashMap<>();
        activeBosses.forEach((summoner, boss) -> encoded.put(summoner.toString(), boss.toString()));
        return encoded;
    }

    public static StrangerEncounterSavedData fromEncoded(Map<String, String> encoded) {
        return new StrangerEncounterSavedData(encoded);
    }
}
