package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Session-scoped per-player exploration Depth and personal boss-bar presentation. */
public final class DungeonProgressionService {
    public static final int BLOCKS_PER_DEPTH_POINT = 100;
    private static final double MIN_MULTIPLIER = 0.1D;
    private static final double MAX_MULTIPLIER = 10.0D;
    private static final double MAX_MOVEMENT_PER_TICK = 16.0D;
    private static final Map<UUID, Integer> LAST_SHOWN = new HashMap<>();
    private static final Map<UUID, String> LAST_HUD_TEXT = new HashMap<>();
    private static final Set<UUID> HUD_VISIBLE = new HashSet<>();
    private static final Map<UUID, Position> LAST_POSITIONS = new HashMap<>();
    private static final Map<UUID, ServerLevel> TRACKED_LEVELS = new HashMap<>();

    private record Position(double x, double z) { }

    private DungeonProgressionService() { }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Set<UUID> active = new HashSet<>();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                UUID id = player.getUUID();
                if (!player.isAlive() || !player.level().dimension().equals(DungeonDimensions.DUNGEON)
                        || !(player.level() instanceof ServerLevel dungeon)) {
                    if (TRACKED_LEVELS.containsKey(id)) endExploration(id); else hideHud(player);
                    continue;
                }
                active.add(id);
                if (DungeonService.isChecking(player)) {
                    if (player.tickCount % 10 == 0) syncCheckingHud(player, DungeonService.remainingCheckingTicks(player));
                    continue;
                }
                if (DungeonResetService.isResetting(dungeon)) {
                    TRACKED_LEVELS.put(id, dungeon);
                    LAST_POSITIONS.remove(id);
                    continue;
                }
                Position current = new Position(player.getX(), player.getZ());
                Position previous = LAST_POSITIONS.get(id);
                ServerLevel previousLevel = TRACKED_LEVELS.get(id);
                if (previous == null || previousLevel != dungeon) DungeonSavedData.get(dungeon).beginExploration(id);
                else {
                    double traveled = Math.hypot(current.x() - previous.x(), current.z() - previous.z());
                    if (shouldCountMovement(traveled, player.getDeltaMovement().horizontalDistance()))
                        addTravelDistance(dungeon, id, traveled);
                }
                TRACKED_LEVELS.put(id, dungeon);
                LAST_POSITIONS.put(id, current);
                updateHud(player, DungeonSavedData.get(dungeon).getDepthProgress(id),
                        DungeonSavedData.get(dungeon).getDepthMultiplier(id));
            }
            for (UUID id : new ArrayList<>(TRACKED_LEVELS.keySet())) if (!active.contains(id)) endExploration(id);
        });
    }

    /** Marketplace read hook: returns this player's current exploration Depth, starting at 1. */
    public static int getDepth(ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel dungeon)
                || !dungeon.dimension().equals(DungeonDimensions.DUNGEON)) return 1;
        return getDepth(dungeon, player.getUUID());
    }

    /** Marketplace absolute Depth update hook for the player's active Dungeon run. */
    public static boolean setDepth(ServerPlayer player, int depth) {
        if (player == null || !(player.level() instanceof ServerLevel dungeon)
                || !dungeon.dimension().equals(DungeonDimensions.DUNGEON)) return false;
        boolean changed = setDepth(dungeon, player.getUUID(), depth);
        if (changed) updateHud(player, DungeonSavedData.get(dungeon).getDepthProgress(player.getUUID()),
                DungeonSavedData.get(dungeon).getDepthMultiplier(player.getUUID()));
        return changed;
    }

    /** Marketplace read hook for services that already hold the Dungeon ServerLevel and player UUID. */
    public static int getDepth(ServerLevel dungeon, UUID playerId) {
        return dungeon == null || playerId == null ? 1 : DungeonSavedData.get(dungeon).getDepth(playerId);
    }

    /** Marketplace absolute update hook. Exploration progress remains session-scoped. */
    public static boolean setDepth(ServerLevel dungeon, UUID playerId, int depth) {
        return dungeon != null && playerId != null
                && DungeonSavedData.get(dungeon).setDepth(playerId, Math.max(1, depth));
    }

    /** Marketplace additive update hook; integer overflow is safely saturated. */
    public static int addDepth(ServerLevel dungeon, UUID playerId, int amount) {
        int current = getDepth(dungeon, playerId);
        if (amount <= 0 || dungeon == null || playerId == null) return current;
        int next = current > Integer.MAX_VALUE - amount ? Integer.MAX_VALUE : current + amount;
        setDepth(dungeon, playerId, next);
        return next;
    }

    public static int addDepth(ServerPlayer player, int amount) {
        if (player == null || !(player.level() instanceof ServerLevel dungeon)
                || !dungeon.dimension().equals(DungeonDimensions.DUNGEON)) return getDepth(player);
        int next = addDepth(dungeon, player.getUUID(), amount);
        DungeonSavedData saved = DungeonSavedData.get(dungeon);
        updateHud(player, saved.getDepthProgress(player.getUUID()), saved.getDepthMultiplier(player.getUUID()));
        return next;
    }

    public static boolean awardKillPoints(ServerPlayer player, int points) {
        if (player == null || !player.isAlive() || points <= 0
                || !(player.level() instanceof ServerLevel dungeon)
                || !dungeon.dimension().equals(DungeonDimensions.DUNGEON)
                || DungeonResetService.isResetting(dungeon)) return false;
        DungeonSavedData.DepthProgress progress = addPoints(dungeon, player.getUUID(), points);
        updateHud(player, progress, DungeonSavedData.get(dungeon).getDepthMultiplier(player.getUUID()));
        return true;
    }

    static DungeonSavedData.DepthProgress addKillPointsForGameTest(ServerLevel dungeon, UUID playerId, int points) {
        return addPoints(dungeon, playerId, points);
    }

    private static DungeonSavedData.DepthProgress addPoints(ServerLevel dungeon, UUID playerId, int amount) {
        if (dungeon == null || playerId == null || amount <= 0)
            return dungeon == null ? new DungeonSavedData.DepthProgress(1, 0, 0.0D)
                    : DungeonSavedData.get(dungeon).getDepthProgress(playerId);
        DungeonSavedData saved = DungeonSavedData.get(dungeon);
        DungeonSavedData.DepthProgress current = saved.getDepthProgress(playerId);
        long points = (long) current.points() + amount;
        int level = current.level();
        while (level < Integer.MAX_VALUE && points >= pointsRequiredForDepth(level)) {
            points -= pointsRequiredForDepth(level);
            level++;
        }
        int safePoints = (int) Math.min(Integer.MAX_VALUE, points);
        saved.setDepthProgress(playerId, level, safePoints, current.traveledBlocks());
        return saved.getDepthProgress(playerId);
    }

    /** Persistent Marketplace upgrade; the multiplier is intentionally retained after leaving the Dungeon. */
    public static double getDepthMultiplier(ServerLevel dungeon, UUID playerId) {
        return dungeon == null ? 1.0D : DungeonSavedData.get(dungeon).getDepthMultiplier(playerId);
    }

    public static boolean setDepthMultiplier(ServerLevel dungeon, UUID playerId, double multiplier) {
        if (dungeon == null || playerId == null || !Double.isFinite(multiplier)) return false;
        boolean changed = DungeonSavedData.get(dungeon).setDepthMultiplier(playerId,
                Math.max(MIN_MULTIPLIER, Math.min(MAX_MULTIPLIER, multiplier)));
        if (changed) addTravelDistance(dungeon, playerId, 0.0D);
        return changed;
    }

    /** Starts a fresh run immediately after the player enters the Dungeon. */
    public static void beginExploration(ServerLevel dungeon, ServerPlayer player) {
        if (dungeon == null || player == null) return;
        UUID id = player.getUUID();
        DungeonSavedData saved = DungeonSavedData.get(dungeon);
        saved.beginExploration(id);
        TRACKED_LEVELS.put(id, dungeon);
        LAST_POSITIONS.put(id, new Position(player.getX(), player.getZ()));
        updateHud(player, saved.getDepthProgress(id), saved.getDepthMultiplier(id));
    }

    /** Ends this player's run; only the purchased multiplier survives. */
    public static void endExploration(ServerPlayer player) {
        if (player == null) return;
        if (player.level() instanceof ServerLevel dungeon && dungeon.dimension().equals(DungeonDimensions.DUNGEON))
            DungeonSavedData.get(dungeon).resetExploration(player.getUUID());
        endExploration(player.getUUID());
        hideHud(player);
    }
    private static void endExploration(UUID id) {
        ServerLevel dungeon = TRACKED_LEVELS.remove(id);
        if (dungeon != null && dungeon.dimension().equals(DungeonDimensions.DUNGEON)) {
            DungeonSavedData.get(dungeon).resetExploration(id);
            ServerPlayer player = dungeon.getServer().getPlayerList().getPlayer(id);
            if (player != null) hideHud(player);
        }
        LAST_POSITIONS.remove(id); LAST_SHOWN.remove(id); LAST_HUD_TEXT.remove(id);
    }

    private static boolean shouldCountMovement(double horizontalDistance, double horizontalVelocity) {
        if (!Double.isFinite(horizontalDistance) || horizontalDistance <= 0.0D
                || horizontalDistance > MAX_MOVEMENT_PER_TICK) return false;
        double teleportThreshold = Math.min(MAX_MOVEMENT_PER_TICK,
                Math.max(0.75D, Math.max(0.0D, horizontalVelocity) * 2.0D + 0.25D));
        return horizontalDistance <= teleportThreshold;
    }

    private static DungeonSavedData.DepthProgress addTravelDistance(ServerLevel dungeon, UUID playerId, double distance) {
        DungeonSavedData saved = DungeonSavedData.get(dungeon);
        DungeonSavedData.DepthProgress current = saved.getDepthProgress(playerId);
        double requiredBlocks = blocksRequiredForPoint(saved.getDepthMultiplier(playerId));
        double accumulated = current.traveledBlocks() + Math.max(0.0D, distance);
        long gained = (long) Math.floor(accumulated / requiredBlocks);
        double remainder = accumulated - gained * requiredBlocks;
        long points = (long) current.points() + gained;
        int level = current.level();
        while (level < Integer.MAX_VALUE && points >= pointsRequiredForDepth(level)) {
            points -= pointsRequiredForDepth(level);
            level++;
        }
        int safePoints = (int) Math.min(Integer.MAX_VALUE, points);
        saved.setDepthProgress(playerId, level, safePoints, remainder);
        return saved.getDepthProgress(playerId);
    }

    private static double blocksRequiredForPoint(double multiplier) {
        double safe = Math.max(MIN_MULTIPLIER, Math.min(MAX_MULTIPLIER, multiplier));
        return BLOCKS_PER_DEPTH_POINT / safe;
    }

    /** Required Depth Points to advance from the supplied Depth level. */
    public static int pointsRequiredForDepth(int level) {
        long safeLevel = Math.max(1L, level);
        int[] earlyDepthCosts = {8, 12, 18, 26, 35, 45, 57, 71, 86, 102};
        if (safeLevel <= earlyDepthCosts.length) return earlyDepthCosts[(int) safeLevel - 1];
        double beyondTen = safeLevel - 10.0D;
        double required = 102.0D + beyondTen * 18.0D + beyondTen * (beyondTen - 1.0D) / 2.0D;
        return (int) Math.min(Integer.MAX_VALUE, required);
    }

    private static String formatHud(DungeonSavedData.DepthProgress progress, double multiplier) {
        int requiredPoints = pointsRequiredForDepth(progress.level());
        int requiredBlocks = (int) Math.ceil(blocksRequiredForPoint(multiplier));
        int traveled = Math.max(0, Math.min(requiredBlocks, (int) Math.floor(progress.traveledBlocks())));
        return "Depth " + progress.level() + " | Depth Points to Next Depth: " + progress.points() + "/" + requiredPoints
                + " | Exploration Distance: " + traveled + "/" + requiredBlocks + " Blocks";
    }

    static String formatHudForGameTest(DungeonSavedData.DepthProgress progress, double multiplier) {
        return formatHud(progress, multiplier);
    }

    private static void updateHud(ServerPlayer player, DungeonSavedData.DepthProgress progress, double multiplier) {
        UUID id = player.getUUID();
        String hud = formatHud(progress, multiplier);
        String previous = LAST_HUD_TEXT.put(id, hud);
        LAST_SHOWN.put(id, progress.level());
        if (player.tickCount % 10 == 0 || !hud.equals(previous))
            syncHud(player, progress, multiplier, false, 0, false, 0, 0);
    }
    private static void syncHud(ServerPlayer player, DungeonSavedData.DepthProgress progress, double multiplier,
                                boolean checking, int checkingTicks, boolean resetting, int processed, int total) {
        if (player == null || progress == null) return;
        int requiredPoints = pointsRequiredForDepth(progress.level());
        int requiredBlocks = (int) Math.ceil(blocksRequiredForPoint(multiplier));
        int explored = Math.max(0, Math.min(requiredBlocks, (int) Math.floor(progress.traveledBlocks())));
        HUD_VISIBLE.add(player.getUUID());
        ServerPlayNetworking.send(player, new DungeonResetHudSyncPayload(true, progress.level(), progress.points(),
                requiredPoints, explored, requiredBlocks, checking, Math.max(0, checkingTicks),
                resetting, Math.max(0, processed), Math.max(0, total)));
    }
    public static void syncCheckingHud(ServerPlayer player, int remainingTicks) {
        if (player == null || !(player.level() instanceof ServerLevel dungeon)) return;
        DungeonSavedData saved = DungeonSavedData.get(dungeon);
        syncHud(player, saved.getDepthProgress(player.getUUID()), saved.getDepthMultiplier(player.getUUID()),
                true, remainingTicks, false, 0, 0);
    }
    public static void syncResetHud(ServerPlayer player, int processed, int total) {
        if (player == null || !(player.level() instanceof ServerLevel dungeon)) return;
        DungeonSavedData saved = DungeonSavedData.get(dungeon);
        syncHud(player, saved.getDepthProgress(player.getUUID()), saved.getDepthMultiplier(player.getUUID()),
                false, 0, true, processed, total);
    }
    public static void hideHud(ServerPlayer player) {
        if (player != null && HUD_VISIBLE.remove(player.getUUID()))
            ServerPlayNetworking.send(player, new DungeonResetHudSyncPayload(false, 1, 0, 1, 0, 100, false, 0, false, 0, 0));
    }

    public static void onDisconnect(ServerPlayer player) { endExploration(player); }

    static void clearForGameTest() {
        HUD_VISIBLE.clear(); LAST_SHOWN.clear(); LAST_HUD_TEXT.clear();
        LAST_POSITIONS.clear(); TRACKED_LEVELS.clear();
    }
    static int depthForGameTest(ServerPlayer player) { return getDepth(player); }
    static void updateHudForGameTest(ServerPlayer player, int depth) {
        if (player.level() instanceof ServerLevel dungeon) {
            DungeonSavedData.get(dungeon).setDepth(player.getUUID(), depth);
            updateHud(player, DungeonSavedData.get(dungeon).getDepthProgress(player.getUUID()),
                    DungeonSavedData.get(dungeon).getDepthMultiplier(player.getUUID()));
        }
    }
    static int shownDepthForGameTest(UUID id) { return LAST_SHOWN.getOrDefault(id, 0); }
    static boolean hasIndependentHudForGameTest(UUID first, UUID second) {
        return first != null && second != null && LAST_HUD_TEXT.containsKey(first)
                && LAST_HUD_TEXT.containsKey(second) && !LAST_HUD_TEXT.get(first).equals(LAST_HUD_TEXT.get(second));
    }
    static boolean hasBossBarForGameTest(UUID id) { return false; }
    static void refreshHudForGameTest(ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel dungeon)) return;
        UUID id = player.getUUID();
        DungeonSavedData saved = DungeonSavedData.get(dungeon);
        updateHud(player, saved.getDepthProgress(id), saved.getDepthMultiplier(id));
    }
    static String shownHudForGameTest(UUID id) { return LAST_HUD_TEXT.getOrDefault(id, ""); }
    static int pointsRequiredForDepthForGameTest(int level) { return pointsRequiredForDepth(level); }
    static double blocksRequiredForPointForGameTest(double multiplier) { return blocksRequiredForPoint(multiplier); }
    static DungeonSavedData.DepthProgress addTravelDistanceForGameTest(ServerLevel level, UUID id, double distance) {
        return addTravelDistance(level, id, distance);
    }
    static boolean shouldCountMovementForGameTest(double distance, double velocity) {
        return shouldCountMovement(distance, velocity);
    }
    static String formatHudForGameTest(int level, int points, double traveled, double multiplier) {
        return formatHud(new DungeonSavedData.DepthProgress(level, points, traveled), multiplier);
    }
}
