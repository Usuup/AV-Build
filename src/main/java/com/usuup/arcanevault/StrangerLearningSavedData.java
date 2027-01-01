package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Persistent, per-player combat observations used by The Stranger. */
public final class StrangerLearningSavedData extends SavedData {
    private static final Codec<Profile> PROFILE_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("melee_observations", 0).forGetter(Profile::meleeObservations),
            Codec.INT.optionalFieldOf("ranged_observations", 0).forGetter(Profile::rangedObservations),
            Codec.INT.optionalFieldOf("shield_observations", 0).forGetter(Profile::shieldObservations),
            Codec.INT.optionalFieldOf("jump_observations", 0).forGetter(Profile::jumpObservations),
            Codec.INT.optionalFieldOf("parry_observations", 0).forGetter(Profile::parryObservations),
            Codec.INT.optionalFieldOf("healing_observations", 0).forGetter(Profile::healingObservations),
            Codec.INT.optionalFieldOf("spacing_observations", 0).forGetter(Profile::spacingObservations),
            Codec.INT.optionalFieldOf("dodge_observations", 0).forGetter(Profile::dodgeObservations),
            Codec.FLOAT.optionalFieldOf("last_health", 20.0F).forGetter(Profile::lastHealth)
    ).apply(instance, Profile::new));

    private static final Codec<StrangerLearningSavedData> CODEC =
            Codec.unboundedMap(Codec.STRING, PROFILE_CODEC).xmap(StrangerLearningSavedData::new,
                    data -> Map.copyOf(data.profiles));
    private static final SavedDataType<StrangerLearningSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "stranger_learning"),
            StrangerLearningSavedData::new, CODEC, null);

    private final Map<String, Profile> profiles = new HashMap<>();

    public StrangerLearningSavedData() {}

    private StrangerLearningSavedData(Map<String, Profile> profiles) {
        profiles.forEach((id, profile) -> {
            try {
                UUID.fromString(id);
                this.profiles.put(id, profile);
            } catch (IllegalArgumentException ignored) {
                // Ignore malformed player keys instead of preventing world loading.
            }
        });
    }

    public static StrangerLearningSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public Profile profile(UUID playerId) {
        return profiles.computeIfAbsent(playerId.toString(), ignored -> {
            setDirty();
            return new Profile(0, 0, 0, 0, 0, 0, 0, 0, 20.0F);
        });
    }

    public record Profile(
            int meleeObservations,
            int rangedObservations,
            int shieldObservations,
            int jumpObservations,
            int parryObservations,
            int healingObservations,
            int spacingObservations,
            int dodgeObservations,
            float lastHealth
    ) {
        public Profile observe(int melee, int ranged, int shield, int jump, int parry, int healing, float health) {
            return observe(melee, ranged, shield, jump, parry, healing, 0, 0, health);
        }

        public Profile observe(int melee, int ranged, int shield, int jump, int parry,
                               int healing, int spacing, int dodge, float health) {
            return new Profile(
                    clamp(meleeObservations + melee),
                    clamp(rangedObservations + ranged),
                    clamp(shieldObservations + shield),
                    clamp(jumpObservations + jump),
                    clamp(parryObservations + parry),
                    clamp(healingObservations + healing),
                    clamp(spacingObservations + spacing),
                    clamp(dodgeObservations + dodge),
                    Math.max(0.0F, health)
            );
        }

        private static int clamp(int value) {
            return Math.max(0, Math.min(1_000_000, value));
        }
    }

    public void saveProfile(UUID playerId, Profile profile) {
        profiles.put(playerId.toString(), profile);
        setDirty();
    }
}
