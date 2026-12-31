package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class OathboundRemnantSavedData extends SavedData {
    public record TemporaryFluidBlock(int x, int y, int z, boolean lava, int fluidLevel) {
        private static final Codec<TemporaryFluidBlock> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("x").forGetter(TemporaryFluidBlock::x),
                Codec.INT.fieldOf("y").forGetter(TemporaryFluidBlock::y),
                Codec.INT.fieldOf("z").forGetter(TemporaryFluidBlock::z),
                Codec.BOOL.fieldOf("lava").forGetter(TemporaryFluidBlock::lava),
                Codec.INT.fieldOf("fluid_level").forGetter(TemporaryFluidBlock::fluidLevel)
        ).apply(i, TemporaryFluidBlock::new));

        public BlockPos pos() {
            return new BlockPos(x, y, z);
        }
    }

    public record BossAiState(String bossUuid, String stateData) {
        private static final Codec<BossAiState> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("boss_uuid").forGetter(BossAiState::bossUuid),
                Codec.STRING.fieldOf("state_data").forGetter(BossAiState::stateData)
        ).apply(i, BossAiState::new));
    }

    private static final long LEGACY_DROP_COOLDOWN_MILLIS = 86_400_000L;
    private static final Codec<OathboundRemnantSavedData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.optionalFieldOf("last_full_moon_day", -1L).forGetter(d -> d.lastFullMoonDay),
            Codec.LONG.optionalFieldOf("last_night_attempt_day", -1L).forGetter(d -> d.lastNightAttemptDay),
            Codec.INT.optionalFieldOf("spawn_chance_percent", 10).forGetter(d -> d.spawnChancePercent),
            Codec.LONG.optionalFieldOf("next_damaged_heirloom_drop_tick", 0L).forGetter(d -> 0L),
            Codec.LONG.optionalFieldOf("next_damaged_heirloom_drop_at_millis", 0L).forGetter(d -> d.nextDropAtMillis),
            Codec.STRING.optionalFieldOf("active_boss_uuid", "").forGetter(d -> d.activeBossUuid),
            Codec.INT.optionalFieldOf("boss_origin_x", 0).forGetter(d -> d.bossOriginX),
            Codec.INT.optionalFieldOf("boss_origin_y", 0).forGetter(d -> d.bossOriginY),
            Codec.INT.optionalFieldOf("boss_origin_z", 0).forGetter(d -> d.bossOriginZ),
            Codec.list(TemporaryFluidBlock.CODEC).optionalFieldOf("temporary_basalt_blocks", List.of())
                    .forGetter(d -> d.temporaryFluidBlocks),
            Codec.list(BossAiState.CODEC).optionalFieldOf("boss_ai_states", List.of())
                    .forGetter(d -> d.bossAiStates),
            Codec.STRING.listOf().optionalFieldOf("claimed_victory_bosses", List.of()).forGetter(d -> d.claimedVictoryBosses)
    ).apply(i, OathboundRemnantSavedData::new));

    public static final SavedDataType<OathboundRemnantSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "oathbound_remnant_event"),
            OathboundRemnantSavedData::new, CODEC, null);

    private long lastFullMoonDay;
    private long lastNightAttemptDay;
    private int spawnChancePercent;
    private long nextDropAtMillis;
    private String activeBossUuid;
    private int bossOriginX, bossOriginY, bossOriginZ;
    private final List<TemporaryFluidBlock> temporaryFluidBlocks = new ArrayList<>();
    private final List<BossAiState> bossAiStates = new ArrayList<>();
    private final List<String> claimedVictoryBosses = new ArrayList<>();

    public OathboundRemnantSavedData() {
        this(-1L, -1L, 10, 0L, 0L, "", 0, 0, 0, List.of(), List.of(), List.of());
    }

    private OathboundRemnantSavedData(long lastDay, long lastNightDay, int chance, long legacyDropTick,
                                      long nextDropMillis, String bossUuid,
                                      int originX, int originY, int originZ,
                                      List<TemporaryFluidBlock> temporaryBlocks, List<BossAiState> savedBossAiStates,
                                      List<String> claimedBosses) {
        lastFullMoonDay = lastDay;
        lastNightAttemptDay = lastNightDay;
        spawnChancePercent = Math.max(10, Math.min(100, chance));
        nextDropAtMillis = Math.max(0L, nextDropMillis);
        if (nextDropAtMillis == 0L && legacyDropTick > 0L) {
            nextDropAtMillis = System.currentTimeMillis() + LEGACY_DROP_COOLDOWN_MILLIS;
        }
        activeBossUuid = bossUuid == null ? "" : bossUuid;
        bossOriginX = originX;
        bossOriginY = originY;
        bossOriginZ = originZ;
        if (temporaryBlocks != null) {
            for (TemporaryFluidBlock entry : temporaryBlocks) {
                if (entry != null && entry.fluidLevel() >= 0 && entry.fluidLevel() <= 15) temporaryFluidBlocks.add(entry);
            }
        }
        if (savedBossAiStates != null) bossAiStates.addAll(savedBossAiStates);
        if (claimedBosses != null) claimedVictoryBosses.addAll(claimedBosses);
    }

    public static OathboundRemnantSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public long getLastFullMoonDay() { return lastFullMoonDay; }
    public long getLastNightAttemptDay() { return lastNightAttemptDay; }

    public boolean recordNightAttempt(long day, boolean spawned) {
        if (day == lastNightAttemptDay) return false;
        lastNightAttemptDay = day;
        spawnChancePercent = OathboundRemnantService.getNextSpawnChance(spawnChancePercent, spawned);
        setDirty();
        return true;
    }

    public boolean claimVictoryReward(UUID bossId) {
        if (bossId == null) return false;
        String key = bossId.toString();
        if (claimedVictoryBosses.contains(key)) return false;
        claimedVictoryBosses.add(key);
        setDirty();
        return true;
    }
    public int getSpawnChancePercent() { return spawnChancePercent; }
    public long getNextDropAtMillis() { return nextDropAtMillis; }

    public UUID getActiveBossUuid() {
        if (activeBossUuid.isBlank()) return null;
        try { return UUID.fromString(activeBossUuid); }
        catch (IllegalArgumentException ignored) { activeBossUuid = ""; setDirty(); return null; }
    }

    public BlockPos getBossOrigin() { return new BlockPos(bossOriginX, bossOriginY, bossOriginZ); }

    public void setBossOrigin(BlockPos pos) {
        if (pos == null) return;
        bossOriginX = pos.getX(); bossOriginY = pos.getY(); bossOriginZ = pos.getZ();
        setDirty();
    }

    public void clearBossOrigin() {
        bossOriginX = 0; bossOriginY = 0; bossOriginZ = 0;
        setDirty();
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

    public boolean claimDamagedHeirloomDrop(long nowMillis) {
        if (!isDropReady(nowMillis, nextDropAtMillis)) return false;
        nextDropAtMillis = OathboundRemnantService.getNextDropAvailableMillis(nowMillis);
        setDirty();
        return true;
    }

    public static boolean isDropReady(long nowMillis, long nextAvailableMillis) {
        return nowMillis >= nextAvailableMillis;
    }

    public BossAiState getBossAiState(UUID bossId) {
        if (bossId == null) return null;
        return bossAiStates.stream().filter(state -> bossId.toString().equals(state.bossUuid())).findFirst().orElse(null);
    }

    public void putBossAiState(BossAiState state) {
        if (state == null || state.bossUuid() == null || state.bossUuid().isBlank()) return;
        for (int i = 0; i < bossAiStates.size(); i++) {
            if (bossAiStates.get(i).bossUuid().equals(state.bossUuid())) {
                if (!bossAiStates.get(i).equals(state)) { bossAiStates.set(i, state); setDirty(); }
                return;
            }
        }
        bossAiStates.add(state); setDirty();
    }

    public void removeBossAiState(UUID bossId) {
        if (bossId != null && bossAiStates.removeIf(state -> bossId.toString().equals(state.bossUuid()))) setDirty();
    }

    public List<TemporaryFluidBlock> getTemporaryFluidBlocks() {
        return List.copyOf(temporaryFluidBlocks);
    }

    public void trackTemporaryFluid(BlockPos pos, boolean lava, int fluidLevel) {
        if (pos == null || fluidLevel < 0 || fluidLevel > 15) return;
        for (int i = 0; i < temporaryFluidBlocks.size(); i++) {
            TemporaryFluidBlock existing = temporaryFluidBlocks.get(i);
            if (existing.x() == pos.getX() && existing.y() == pos.getY() && existing.z() == pos.getZ()) {
                if (existing.lava() != lava || existing.fluidLevel() != fluidLevel) {
                    temporaryFluidBlocks.set(i, new TemporaryFluidBlock(pos.getX(), pos.getY(), pos.getZ(), lava, fluidLevel));
                    setDirty();
                }
                return;
            }
        }
        temporaryFluidBlocks.add(new TemporaryFluidBlock(pos.getX(), pos.getY(), pos.getZ(), lava, fluidLevel));
        setDirty();
    }

    public void removeTemporaryFluid(BlockPos pos) {
        if (pos == null) return;
        boolean changed = temporaryFluidBlocks.removeIf(entry ->
                entry.x() == pos.getX() && entry.y() == pos.getY() && entry.z() == pos.getZ());
        if (changed) setDirty();
    }
}
