package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Persistent UUID-keyed Karsha ledger and Oathkeeper victory reward claims. */
public final class KarshaSavedData extends SavedData {
    private static final Codec<KarshaSavedData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("balances", Map.of())
                    .forGetter(data -> Map.copyOf(data.balances)),
            Codec.STRING.listOf().optionalFieldOf("claimed_oathkeeper_victories", List.of())
                    .forGetter(data -> List.copyOf(data.claimedOathkeeperVictories)),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("pending_experience_levels", Map.of())
                    .forGetter(data -> Map.copyOf(data.pendingExperienceLevels))
    ).apply(i, KarshaSavedData::new));

    public static final SavedDataType<KarshaSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "karsha_currency"),
            KarshaSavedData::new, CODEC, null);

    private final Map<String, Long> balances = new HashMap<>();
    private final Set<String> claimedOathkeeperVictories = new HashSet<>();
    private final Map<String, Integer> pendingExperienceLevels = new HashMap<>();

    public KarshaSavedData() {}

    private KarshaSavedData(Map<String, Long> balances, List<String> claimedVictories,
                            Map<String, Integer> pendingExperienceLevels) {
        if (balances != null) balances.forEach((uuid, balance) -> {
            if (uuid != null && balance != null && balance >= 0L) this.balances.put(uuid, balance);
        });
        if (claimedVictories != null) claimedOathkeeperVictories.addAll(claimedVictories);
        if (pendingExperienceLevels != null) pendingExperienceLevels.forEach((uuid, levels) -> {
            if (uuid != null && levels != null && levels > 0) this.pendingExperienceLevels.put(uuid, levels);
        });
    }

    public static KarshaSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public long getBalance(UUID playerId) {
        return playerId == null ? 0L : balances.getOrDefault(playerId.toString(), 0L);
    }

    public long addBalance(UUID playerId, long amount) {
        if (playerId == null || amount <= 0L) return getBalance(playerId);
        long current = getBalance(playerId);
        long next = current > Long.MAX_VALUE - amount ? Long.MAX_VALUE : current + amount;
        if (next != current) {
            balances.put(playerId.toString(), next);
            setDirty();
        }
        return next;
    }

    public long setBalance(UUID playerId, long amount) {
        if (playerId == null) return 0L;
        long next = Math.max(0L, amount);
        if (getBalance(playerId) != next) {
            balances.put(playerId.toString(), next);
            setDirty();
        }
        return next;
    }

    public boolean claimOathkeeperVictory(UUID bossId) {
        if (bossId == null || !claimedOathkeeperVictories.add(bossId.toString())) return false;
        setDirty();
        return true;
    }

    public void queuePendingExperienceLevels(UUID playerId, int levels) {
        if (playerId == null || levels <= 0) return;
        pendingExperienceLevels.merge(playerId.toString(), levels,
                (current, added) -> current > Integer.MAX_VALUE - added ? Integer.MAX_VALUE : current + added);
        setDirty();
    }

    public int takePendingExperienceLevels(UUID playerId) {
        if (playerId == null) return 0;
        Integer pending = pendingExperienceLevels.remove(playerId.toString());
        if (pending != null) setDirty();
        return pending == null ? 0 : pending;
    }
}
