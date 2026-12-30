package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Persistent lifecycle and per-cell generation state for one Dungeon dimension. */
public final class DungeonSavedData extends SavedData {
    public record ReturnLocation(String dimension, double x, double y, double z, float yaw, float pitch) {
        private static final Codec<ReturnLocation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("dimension").forGetter(ReturnLocation::dimension),
                Codec.DOUBLE.fieldOf("x").forGetter(ReturnLocation::x),
                Codec.DOUBLE.fieldOf("y").forGetter(ReturnLocation::y),
                Codec.DOUBLE.fieldOf("z").forGetter(ReturnLocation::z),
                Codec.FLOAT.fieldOf("yaw").forGetter(ReturnLocation::yaw),
                Codec.FLOAT.fieldOf("pitch").forGetter(ReturnLocation::pitch)
        ).apply(instance, ReturnLocation::new));
    }

    private static final Codec<UUID> UUID_CODEC = Codec.STRING.xmap(UUID::fromString, UUID::toString);
    private static final Codec<Map<Long, Long>> STAMPS_CODEC = Codec.unboundedMap(Codec.STRING, Codec.LONG)
            .xmap(encoded -> {
                Map<Long, Long> decoded = new HashMap<>();
                encoded.forEach((key, value) -> {
                    try { decoded.put(Long.parseLong(key), value); } catch (NumberFormatException ignored) { }
                });
                return decoded;
            }, stamps -> {
                Map<String, Long> encoded = new HashMap<>();
                stamps.forEach((key, value) -> encoded.put(Long.toString(key), value));
                return encoded;
            });

    private static final Codec<Map<String, Integer>> DEPTH_CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT);
    private static final Codec<Map<String, Double>> DOUBLE_DEPTH_CODEC = Codec.unboundedMap(Codec.STRING, Codec.DOUBLE);

    private static final Codec<DungeonSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("arrival_platform_initialized", false).forGetter(data -> data.arrivalPlatformInitialized),
            Codec.LONG.optionalFieldOf("session_id", 0L).forGetter(data -> data.sessionId),
            Codec.LONG.optionalFieldOf("session_seed", 0L).forGetter(data -> data.sessionSeed),
            Codec.BOOL.optionalFieldOf("session_occupied", false).forGetter(data -> data.sessionOccupied),
            Codec.BOOL.optionalFieldOf("spawn_room_initialized", false).forGetter(data -> data.spawnRoomInitialized),
            Codec.BOOL.optionalFieldOf("spawn_core_initialized", false).forGetter(data -> data.spawnCoreInitialized),
            Codec.INT.optionalFieldOf("spawn_template_version", 0).forGetter(data -> data.spawnTemplateVersion),
            Codec.list(UUID_CODEC).optionalFieldOf("active_players", java.util.List.of())
                    .forGetter(data -> java.util.List.copyOf(data.activePlayers)),
            STAMPS_CODEC.optionalFieldOf("cell_session_stamps", Map.of()).forGetter(data -> Map.copyOf(data.cellSessionStamps)),
            STAMPS_CODEC.optionalFieldOf("cell_heights", Map.of()).forGetter(data -> Map.copyOf(data.cellHeights)),
            Codec.unboundedMap(Codec.STRING, ReturnLocation.CODEC).optionalFieldOf("return_locations", Map.of())
                    .forGetter(data -> Map.copyOf(data.returnLocations)),
            DEPTH_CODEC.optionalFieldOf("player_depth", Map.of()).forGetter(data -> Map.copyOf(data.playerDepth)),
            DEPTH_CODEC.optionalFieldOf("player_depth_points", Map.of()).forGetter(data -> Map.copyOf(data.playerDepthPoints)),
            DOUBLE_DEPTH_CODEC.optionalFieldOf("player_depth_travel", Map.of()).forGetter(data -> Map.copyOf(data.playerDepthTravel)),
            DOUBLE_DEPTH_CODEC.optionalFieldOf("player_depth_multiplier", Map.of()).forGetter(data -> Map.copyOf(data.playerDepthMultiplier)),
            Codec.BOOL.optionalFieldOf("rooms_generated", false).forGetter(data -> false)
    ).apply(instance, (platform, id, seed, occupied, spawnRoom, spawnCore, spawnTemplateVersion,
                       players, stamps, heights, locations, depths, points, travel, multipliers, legacyGenerated) ->
            new DungeonSavedData(platform, id, seed, occupied, spawnRoom, spawnCore, spawnTemplateVersion,
                    players, stamps, heights, locations, depths, points, travel, multipliers, legacyGenerated)));

    public static final SavedDataType<DungeonSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon_state"),
            DungeonSavedData::new,
            CODEC,
            null
    );

    private boolean arrivalPlatformInitialized;
    private long sessionId;
    private long sessionSeed;
    private boolean sessionOccupied;
    private boolean spawnRoomInitialized;
    private boolean spawnCoreInitialized;
    private int spawnTemplateVersion;
    private final Set<UUID> activePlayers = new HashSet<>();
    private final Map<Long, Long> cellSessionStamps = new HashMap<>();
    private final Map<Long, Long> cellHeights = new HashMap<>();
    private final Map<String, ReturnLocation> returnLocations = new HashMap<>();
    private final Map<String, Integer> playerDepth = new HashMap<>();
    private final Map<String, Integer> playerDepthPoints = new HashMap<>();
    private final Map<String, Double> playerDepthTravel = new HashMap<>();
    private final Map<String, Double> playerDepthMultiplier = new HashMap<>();

    public record DepthProgress(int level, int points, double traveledBlocks) { }

    public DungeonSavedData() {
        this(false, 0L, ThreadLocalRandom.current().nextLong(), false, false, false, 0, Set.of(), Map.of(), Map.of(), Map.of(),
                Map.of(), Map.of(), Map.of(), Map.of(), false);
    }

    private DungeonSavedData(boolean platform, long id, long seed, boolean occupied, boolean spawnRoom, boolean spawnCore,
                             int spawnTemplateVersion, java.util.Collection<UUID> players,
                             Map<Long, Long> stamps, Map<Long, Long> heights,
                             Map<String, ReturnLocation> locations, Map<String, Integer> depths,
                             Map<String, Integer> points, Map<String, Double> travel,
                             Map<String, Double> multipliers, boolean legacyGenerated) {
        arrivalPlatformInitialized = platform;
        sessionId = Math.max(0L, id);
        sessionSeed = seed == 0L ? ThreadLocalRandom.current().nextLong() : seed;
        sessionOccupied = occupied;
        spawnRoomInitialized = spawnRoom;
        spawnCoreInitialized = spawnCore;
        this.spawnTemplateVersion = Math.max(0, spawnTemplateVersion);
        if (players != null) activePlayers.addAll(players);
        if (stamps != null) cellSessionStamps.putAll(stamps);
        if (heights != null) heights.forEach((key, value) -> cellHeights.put(key, Math.max(9L, Math.min(27L, value))));
        if (locations != null) returnLocations.putAll(locations);
        if (depths != null) depths.forEach((key, value) -> playerDepth.put(key, Math.max(1, value)));
        if (points != null) points.forEach((key, value) -> playerDepthPoints.put(key, Math.max(0, value)));
        if (travel != null) travel.forEach((key, value) -> {
            if (value != null && Double.isFinite(value)) playerDepthTravel.put(key, Math.max(0.0D, value));
        });
        if (multipliers != null) multipliers.forEach((key, value) -> {
            if (value != null && Double.isFinite(value)) playerDepthMultiplier.put(key, Math.max(0.1D, Math.min(10.0D, value)));
        });
        // A24 used a global rooms_generated flag. Mark its original 5x5 footprint stale
        // so those persisted structures are cleared lazily without touching region files.
        if (legacyGenerated && cellSessionStamps.isEmpty()) {
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                cellSessionStamps.put(packCell(x, z), sessionId - 1L);
            }
        }
    }

    public static DungeonSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean isArrivalPlatformInitialized() { return arrivalPlatformInitialized; }
    public void markArrivalPlatformInitialized() {
        if (!arrivalPlatformInitialized) { arrivalPlatformInitialized = true; setDirty(); }
    }

    public long sessionId() { return sessionId; }
    public long sessionSeed() { return sessionSeed; }
    public boolean isSessionOccupied() { return sessionOccupied; }
    public boolean isSpawnRoomInitialized() { return spawnCoreInitialized; }
    public boolean isLegacySpawnRoomInitialized() { return spawnRoomInitialized; }
    public int spawnTemplateVersion() { return spawnTemplateVersion; }
    public boolean isSpawnTemplateV2() { return spawnTemplateVersion >= 2; }
    public void markSpawnTemplateVersion(int version) {
        int safeVersion = Math.max(0, version);
        if (spawnTemplateVersion != safeVersion) {
            spawnTemplateVersion = safeVersion;
            setDirty();
        }
    }
    public void markSpawnRoomInitialized() {
        if (!spawnRoomInitialized || !spawnCoreInitialized) {
            spawnRoomInitialized = true;
            spawnCoreInitialized = true;
            setDirty();
        }
    }
    public boolean isPermanentSpawnCell(int cellX, int cellZ) {
        return spawnCoreInitialized && cellX >= -1 && cellX <= 1 && cellZ >= -1 && cellZ <= 1;
    }

    /** Marks occupancy only when the value changes, avoiding dirty writes on every tick. */
    public boolean setSessionOccupied(boolean occupied) {
        if (sessionOccupied == occupied) return false;
        sessionOccupied = occupied;
        setDirty();
        return true;
    }

    /** Called exactly once on the occupied -> empty transition. */
    public void advanceSession() {
        sessionId++;
        sessionSeed = mix64(sessionSeed + 0x9E3779B97F4A7C15L + sessionId);
        setDirty();
    }

    public Set<UUID> activePlayers() { return Set.copyOf(activePlayers); }
    public Map<Long, Long> cellSessionStamps() { return Map.copyOf(cellSessionStamps); }
    public Map<Long, Long> cellHeights() { return Map.copyOf(cellHeights); }
    public int cellHeight(int cellX, int cellZ) {
        long height = cellHeights.getOrDefault(packCell(cellX, cellZ), (long) DungeonGenerator.ROOM_HEIGHT);
        return (int) Math.max(9L, Math.min(27L, height));
    }
    public int groupHeight(int anchorX, int anchorZ) {
        int height = DungeonGenerator.ROOM_HEIGHT;
        for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++)
            height = Math.max(height, cellHeight(anchorX + dx, anchorZ + dz));
        return height;
    }
    public void setCellHeight(int cellX, int cellZ, int height) {
        if (isPermanentSpawnCell(cellX, cellZ)) return;
        long key = packCell(cellX, cellZ);
        long safeHeight = Math.max(9L, Math.min(27L, ((Math.max(9, height) + 8) / 9) * 9L));
        if (!Long.valueOf(safeHeight).equals(cellHeights.put(key, safeHeight))) setDirty();
    }
    public long cellStamp(int cellX, int cellZ) {
        return isPermanentSpawnCell(cellX, cellZ) ? sessionId
                : cellSessionStamps.getOrDefault(packCell(cellX, cellZ), Long.MIN_VALUE);
    }
    public void removeCellStamps(Set<Long> cells) {
        if (cells == null || cells.isEmpty()) return;
        boolean changed = false;
        for (long key : cells) {
            changed |= cellSessionStamps.remove(key) != null;
            changed |= cellHeights.remove(key) != null;
        }
        if (changed) setDirty();
    }

    public boolean addActivePlayer(UUID playerId) {
        if (playerId == null || !activePlayers.add(playerId)) return false;
        setDirty();
        return true;
    }

    /** Returns true only for the unique non-empty -> empty transition. */
    public boolean removeActivePlayerAndResetIfLast(UUID playerId) {
        if (playerId == null || !activePlayers.remove(playerId)) return false;
        if (!activePlayers.isEmpty()) { setDirty(); return false; }
        sessionId++;
        sessionSeed = mix64(sessionSeed + 0x9E3779B97F4A7C15L + sessionId);
        setDirty();
        return true;
    }

    /** Clears stale online membership after a server restart/crash. */
    public boolean resetOrphanedSession() {
        if (activePlayers.isEmpty()) return false;
        activePlayers.clear();
        sessionId++;
        sessionSeed = mix64(sessionSeed + 0x9E3779B97F4A7C15L + sessionId);
        setDirty();
        return true;
    }

    public void stampCell(int cellX, int cellZ) {
        stampCell(cellX, cellZ, cellHeight(cellX, cellZ));
    }
    public void stampCell(int cellX, int cellZ, int height) {
        if (isPermanentSpawnCell(cellX, cellZ)) return;
        setCellHeight(cellX, cellZ, height);
        long key = packCell(cellX, cellZ);
        if (!Long.valueOf(sessionId).equals(cellSessionStamps.put(key, sessionId))) setDirty();
    }
    public void markCellStale(int cellX, int cellZ) {
        if (isPermanentSpawnCell(cellX, cellZ)) return;
        long staleSession = sessionId - 1L;
        long key = packCell(cellX, cellZ);
        if (!Long.valueOf(staleSession).equals(cellSessionStamps.put(key, staleSession))) setDirty();
    }

    public static long packCell(int cellX, int cellZ) {
        return ((long) cellX << 32) | (cellZ & 0xffffffffL);
    }

    public static int unpackCellX(long packed) { return (int) (packed >> 32); }
    public static int unpackCellZ(long packed) { return (int) packed; }

    private static long mix64(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    public int getDepth(UUID playerId) {
        return playerId == null ? 1 : Math.max(1, playerDepth.getOrDefault(playerId.toString(), 1));
    }
    public DepthProgress getDepthProgress(UUID playerId) {
        if (playerId == null) return new DepthProgress(1, 0, 0.0D);
        String key = playerId.toString();
        return new DepthProgress(getDepth(playerId), Math.max(0, playerDepthPoints.getOrDefault(key, 0)),
                Math.max(0.0D, playerDepthTravel.getOrDefault(key, 0.0D)));
    }
    public boolean setDepthProgress(UUID playerId, int level, int points, double traveledBlocks) {
        if (playerId == null) return false;
        String key = playerId.toString();
        int safeLevel = Math.max(1, level);
        int safePoints = Math.max(0, points);
        double safeTravel = Double.isFinite(traveledBlocks) ? Math.max(0.0D, traveledBlocks) : 0.0D;
        boolean changed = playerDepth.getOrDefault(key, 1) != safeLevel
                || playerDepthPoints.getOrDefault(key, 0) != safePoints
                || Double.compare(playerDepthTravel.getOrDefault(key, 0.0D), safeTravel) != 0;
        if (!changed) return false;
        playerDepth.put(key, safeLevel);
        playerDepthPoints.put(key, safePoints);
        playerDepthTravel.put(key, safeTravel);
        setDirty();
        return true;
    }
    /** Starts a fresh per-player Dungeon exploration; multiplier ownership survives exits. */
    public void beginExploration(UUID playerId) { setDepthProgress(playerId, 1, 0, 0.0D); }
    /** Discards all exploration-earned Depth when this player leaves the Dungeon. */
    public boolean resetExploration(UUID playerId) {
        if (playerId == null) return false;
        String key = playerId.toString();
        boolean changed = playerDepth.remove(key) != null;
        changed |= playerDepthPoints.remove(key) != null;
        changed |= playerDepthTravel.remove(key) != null;
        if (changed) setDirty();
        return changed;
    }
    public double getDepthMultiplier(UUID playerId) {
        return playerId == null ? 1.0D : Math.max(0.1D, Math.min(10.0D,
                playerDepthMultiplier.getOrDefault(playerId.toString(), 1.0D)));
    }
    public boolean setDepthMultiplier(UUID playerId, double multiplier) {
        if (playerId == null || !Double.isFinite(multiplier)) return false;
        String key = playerId.toString();
        double safe = Math.max(0.1D, Math.min(10.0D, multiplier));
        if (Double.compare(playerDepthMultiplier.getOrDefault(key, 1.0D), safe) == 0) return false;
        playerDepthMultiplier.put(key, safe);
        setDirty();
        return true;
    }
    public boolean setDepth(UUID playerId, int depth) {
        if (playerId == null) return false;
        int safeDepth = Math.max(1, depth);
        String key = playerId.toString();
        boolean changed = playerDepth.getOrDefault(key, 1) != safeDepth
                || playerDepthPoints.getOrDefault(key, 0) != 0
                || Double.compare(playerDepthTravel.getOrDefault(key, 0.0D), 0.0D) != 0;
        if (!changed) return false;
        playerDepth.put(key, safeDepth);
        playerDepthPoints.put(key, 0);
        playerDepthTravel.put(key, 0.0D);
        setDirty();
        return true;
    }

    public ReturnLocation getReturnLocation(UUID playerId) {
        return playerId == null ? null : returnLocations.get(playerId.toString());
    }
    public boolean hasReturnLocation(UUID playerId) { return getReturnLocation(playerId) != null; }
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
