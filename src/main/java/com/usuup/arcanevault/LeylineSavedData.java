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

/**
 * Server-wide Leyline bank. Because this uses MinecraftServer data storage,
 * balances are shared between dimensions but remain separate between worlds.
 */
public final class LeylineSavedData extends SavedData {
    private static final PlayerBalance EMPTY = new PlayerBalance(0, 0);

    private static final Codec<PlayerBalance> PLAYER_BALANCE_CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.INT.fieldOf("bank").forGetter(PlayerBalance::bank),
                    Codec.INT.fieldOf("remainder").forGetter(PlayerBalance::remainder)
            ).apply(instance, PlayerBalance::new));

    private static final Codec<Map<String, PlayerBalance>> PLAYERS_CODEC =
            Codec.unboundedMap(Codec.STRING, PLAYER_BALANCE_CODEC);

    private static final Codec<LeylineSavedData> CODEC = PLAYERS_CODEC.xmap(
            LeylineSavedData::new,
            data -> Map.copyOf(data.players)
    );

    private static final SavedDataType<LeylineSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "leyline_bank"),
            LeylineSavedData::new,
            CODEC,
            null
    );

    private final Map<String, PlayerBalance> players;

    public LeylineSavedData() {
        this.players = new HashMap<>();
    }

    private LeylineSavedData(Map<String, PlayerBalance> players) {
        this.players = new HashMap<>();
        players.forEach((uuid, balance) -> {
            if (uuid != null && balance != null) {
                this.players.put(uuid, normalize(balance));
            }
        });
    }

    public static LeylineSavedData get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    public PlayerBalance getBalance(UUID playerId) {
        return players.getOrDefault(playerId.toString(), EMPTY);
    }

    /**
     * Converts one player XP award event using the approved 15:1 ratio.
     *
     * If the bank is already full/over-cap before this event, the event is ignored
     * and the old remainder is retained. If this event fills the bank, all XP
     * remaining in the same event is discarded and the remainder is reset to zero.
     */
    public void recordExperience(UUID playerId, int gainedPlayerXp, int capacity) {
        if (playerId == null || gainedPlayerXp <= 0 || capacity <= 0) {
            return;
        }

        String key = playerId.toString();
        PlayerBalance current = players.getOrDefault(key, EMPTY);

        // Full/over-cap before the event: discard the event, preserve old remainder.
        if (current.bank() >= capacity) {
            return;
        }

        long combinedXp = (long) current.remainder() + gainedPlayerXp;
        int newLeylineXp = (int) (combinedXp / 15L);
        int nextBank = Math.min(capacity, current.bank() + newLeylineXp);
        int nextRemainder = (int) (combinedXp % 15L);

        // Filling the bank mid-event discards the remaining part of this event.
        if (nextBank >= capacity) {
            nextRemainder = 0;
        }

        PlayerBalance updated = new PlayerBalance(nextBank, nextRemainder);
        if (!updated.equals(current)) {
            players.put(key, updated);
            setDirty();
        }
    }

    public boolean spend(UUID playerId, int amount) {
        if (playerId == null || amount <= 0) {
            return false;
        }

        String key = playerId.toString();
        PlayerBalance current = players.getOrDefault(key, EMPTY);
        if (current.bank() < amount) {
            return false;
        }

        players.put(key, new PlayerBalance(current.bank() - amount, current.remainder()));
        setDirty();
        return true;
    }

    private static PlayerBalance normalize(PlayerBalance balance) {
        int bank = Math.max(0, balance.bank());
        int remainder = Math.max(0, Math.min(14, balance.remainder()));
        return new PlayerBalance(bank, remainder);
    }

    public record PlayerBalance(int bank, int remainder) {
    }
}
