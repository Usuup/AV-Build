package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import java.util.UUID;

public final class OathboundRemnantSavedData extends SavedData {
    private static final Codec<OathboundRemnantSavedData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.optionalFieldOf("last_full_moon_day", -1L).forGetter(d -> d.lastFullMoonDay),
            Codec.INT.optionalFieldOf("spawn_chance_percent", 10).forGetter(d -> d.spawnChancePercent),
            Codec.LONG.optionalFieldOf("next_damaged_heirloom_drop_tick", 0L).forGetter(d -> d.nextDropTick),
            Codec.STRING.optionalFieldOf("active_boss_uuid", "").forGetter(d -> d.activeBossUuid)
    ).apply(i, OathboundRemnantSavedData::new));

    public static final SavedDataType<OathboundRemnantSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "oathbound_remnant_event"),
            OathboundRemnantSavedData::new, CODEC, null);

    private long lastFullMoonDay;
    private int spawnChancePercent;
    private long nextDropTick;
    private String activeBossUuid;

    public OathboundRemnantSavedData() { this(-1L, 10, 0L, ""); }

    private OathboundRemnantSavedData(long lastDay, int chance, long nextDrop, String bossUuid) {
        lastFullMoonDay = lastDay;
        spawnChancePercent = Math.max(10, Math.min(100, chance));
        nextDropTick = Math.max(0L, nextDrop);
        activeBossUuid = bossUuid == null ? "" : bossUuid;
    }

    public static OathboundRemnantSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public long getLastFullMoonDay() { return lastFullMoonDay; }
    public int getSpawnChancePercent() { return spawnChancePercent; }
    public long getNextDropTick() { return nextDropTick; }

    public UUID getActiveBossUuid() {
        if (activeBossUuid.isBlank()) return null;
        try { return UUID.fromString(activeBossUuid); }
        catch (IllegalArgumentException ignored) { activeBossUuid = ""; setDirty(); return null; }
    }

    public void setActiveBoss(UUID uuid) {
        activeBossUuid = uuid == null ? "" : uuid.toString();
        setDirty();
    }

    public void clearActiveBoss(UUID uuid) {
        if (uuid != null && uuid.toString().equals(activeBossUuid)) {
            activeBossUuid = "";
            setDirty();
        }
    }

    public boolean recordFullMoonAttempt(long day, boolean spawned) {
        if (day == lastFullMoonDay) return false;
        lastFullMoonDay = day;
        spawnChancePercent = OathboundRemnantService.getNextSpawnChance(spawnChancePercent, spawned);
        setDirty();
        return true;
    }

    public void markFullMoonProcessedWithoutPity(long day) {
        if (day != lastFullMoonDay) { lastFullMoonDay = day; setDirty(); }
    }

    public boolean claimDamagedHeirloomDrop(long now) {
        if (!isDropReady(now, nextDropTick)) return false;
        nextDropTick = OathboundRemnantService.getNextDropAvailableGameTime(now);
        setDirty();
        return true;
    }

    public static boolean isDropReady(long now, long nextAvailable) {
        return now >= nextAvailable;
    }
}
