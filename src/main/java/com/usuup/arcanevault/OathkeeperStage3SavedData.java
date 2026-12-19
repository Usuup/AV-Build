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

/** Persistent Stage 3 duel, return-location, and reward-idempotency registry. */
public final class OathkeeperStage3SavedData extends SavedData {
    public record DuelRecord(String playerUuid, String weaponUuid, String dimension,
                             double x, double y, double z, float yaw, float pitch,
                             int originalOathstrike, String bossUuid, boolean victory, long victoryStartedAt) {
        public DuelRecord(String playerUuid, String weaponUuid, String dimension, double x, double y, double z,
                          float yaw, float pitch, int originalOathstrike, String bossUuid, boolean victory) {
            this(playerUuid, weaponUuid, dimension, x, y, z, yaw, pitch, originalOathstrike, bossUuid, victory, 0L);
        }
        static final Codec<DuelRecord> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("player_uuid").forGetter(DuelRecord::playerUuid),
                Codec.STRING.fieldOf("weapon_uuid").forGetter(DuelRecord::weaponUuid),
                Codec.STRING.fieldOf("dimension").forGetter(DuelRecord::dimension),
                Codec.DOUBLE.fieldOf("x").forGetter(DuelRecord::x),
                Codec.DOUBLE.fieldOf("y").forGetter(DuelRecord::y),
                Codec.DOUBLE.fieldOf("z").forGetter(DuelRecord::z),
                Codec.FLOAT.fieldOf("yaw").forGetter(DuelRecord::yaw),
                Codec.FLOAT.fieldOf("pitch").forGetter(DuelRecord::pitch),
                Codec.INT.optionalFieldOf("original_oathstrike", 0).forGetter(DuelRecord::originalOathstrike),
                Codec.STRING.optionalFieldOf("boss_uuid", "").forGetter(DuelRecord::bossUuid),
                Codec.BOOL.optionalFieldOf("victory", false).forGetter(DuelRecord::victory),
                Codec.LONG.optionalFieldOf("victory_started_at", 0L).forGetter(DuelRecord::victoryStartedAt)
        ).apply(i, DuelRecord::new));
        public UUID playerId() { return UUID.fromString(playerUuid); }
        public UUID weaponId() { return UUID.fromString(weaponUuid); }
        public UUID bossId() { return bossUuid == null || bossUuid.isBlank() ? null : UUID.fromString(bossUuid); }
        public DuelRecord withBoss(UUID id) {
            return new DuelRecord(playerUuid, weaponUuid, dimension, x, y, z, yaw, pitch,
                    originalOathstrike, id == null ? "" : id.toString(), victory, victoryStartedAt);
        }
        public DuelRecord withVictory() { return withVictory(0L); }
        public DuelRecord withVictory(long now) {
            return new DuelRecord(playerUuid, weaponUuid, dimension, x, y, z, yaw, pitch,
                    originalOathstrike, bossUuid, true, Math.max(0L, now));
        }
    }

    private static final Codec<OathkeeperStage3SavedData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING, DuelRecord.CODEC)
                    .optionalFieldOf("duels", Map.of()).forGetter(d -> Map.copyOf(d.duels)),
            Codec.STRING.listOf().optionalFieldOf("claimed_sigils", java.util.List.of())
                    .forGetter(d -> java.util.List.copyOf(d.claimedSigils))
    ).apply(i, OathkeeperStage3SavedData::new));

    public static final SavedDataType<OathkeeperStage3SavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "oathkeeper_stage3"),
            OathkeeperStage3SavedData::new, CODEC, null);

    private final Map<String, DuelRecord> duels = new HashMap<>();
    private final java.util.Set<String> claimedSigils = new java.util.HashSet<>();

    public OathkeeperStage3SavedData() {}
    private OathkeeperStage3SavedData(Map<String, DuelRecord> records, java.util.List<String> claimed) {
        if (records != null) duels.putAll(records);
        if (claimed != null) claimedSigils.addAll(claimed);
    }
    public static OathkeeperStage3SavedData get(MinecraftServer server) {
        if (server == null) return null;
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }
    public DuelRecord get(UUID player) { return player == null ? null : duels.get(player.toString()); }
    public DuelRecord findByBoss(UUID boss) {
        if (boss == null) return null;
        for (DuelRecord record : duels.values()) if (boss.toString().equals(record.bossUuid())) return record;
        return null;
    }
    public void put(DuelRecord record) { if (record != null) { duels.put(record.playerUuid(), record); setDirty(); } }
    public DuelRecord remove(UUID player) {
        if (player == null) return null;
        DuelRecord r = duels.remove(player.toString());
        if (r != null) setDirty();
        return r;
    }
    public boolean claimSigil(UUID weapon) {
        if (weapon == null || !claimedSigils.add(weapon.toString())) return false;
        setDirty();
        return true;
    }
    public boolean hasClaimedSigil(UUID weapon) { return weapon != null && claimedSigils.contains(weapon.toString()); }
}
