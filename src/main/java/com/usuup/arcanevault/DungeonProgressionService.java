package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;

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
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
    private static final Map<UUID, Integer> LAST_SHOWN = new HashMap<>();
    private static final Map<UUID, String> LAST_HUD_TEXT = new HashMap<>();
    private static final Map<UUID, Float> LAST_PROGRESS = new HashMap<>();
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
                        || DungeonService.isChecking(player)
                        || !(player.level() instanceof ServerLevel dungeon)) {
                    if (TRACKED_LEVELS.containsKey(id)) endExploration(id);
                    removeBar(player);
                    continue;
                }

                active.add(id);
                if (DungeonResetService.isResetting(dungeon)) {
                    TRACKED_LEVELS.put(id, dungeon);
                    LAST_POSITIONS.remove(id);
                    removeBar(player);
                    continue;
                }

                Position current = new Position(player.getX(), player.getZ());
                Position previous = LAST_POSITIONS.get(id);
                ServerLevel previousLevel = TRACKED_LEVELS.get(id);
                if (previous == null || previousLevel != dungeon) {
                    DungeonSavedData.get(dungeon).beginExploration(id);
                } else {
                    double dx = current.x() - previous.x();
                    double dz = current.z() - previous.z();
                    double traveled = Math.hypot(dx, dz);
                    double horizontalVelocity = player.getDeltaMovement().horizontalDistance();
                    if (shouldCountMovement(traveled, horizontalVelocity)) {
                        addTravelDistance(dungeon, id, traveled);
                    }
                }
                TRACKED_LEVELS.put(id, dungeon);
                LAST_POSITIONS.put(id, current);
                updateBar(player, DungeonSavedData.get(dungeon).getDepthProgress(id),
                        DungeonSavedData.get(dungeon).getDepthMultiplier(id));
            }

            for (UUID id : new ArrayList<>(TRACKED_LEVELS.keySet())) {
                if (!active.contains(id)) endExploration(id);
            }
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
        if (changed) updateBar(player, DungeonSavedData.get(dungeon).getDepthProgress(player.getUUID()),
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
        return addDepth(dungeon, player.getUUID(), amount);
    }

    public static boolean awardKillPoints(ServerPlayer player, int points) {
        if (player == null || !player.isAlive() || points <= 0
                || !(player.level() instanceof ServerLevel dungeon)
                || !dungeon.dimension().equals(DungeonDimensions.DUNGEON)
                || DungeonResetService.isResetting(dungeon)) return false;
        DungeonSavedData.DepthProgress progress = addPoints(dungeon, player.getUUID(), points);
        updateBar(player, progress, DungeonSavedData.get(dungeon).getDepthMultiplier(player.getUUID()));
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
        updateBar(player, saved.getDepthProgress(id), saved.getDepthMultiplier(id));
    }

    /** Ends this player's run; only the purchased multiplier survives. */
    public static void endExploration(ServerPlayer player) {
        if (player == null) return;
        if (player.level() instanceof ServerLevel dungeon && dungeon.dimension().equals(DungeonDimensions.DUNGEON)) {
            DungeonSavedData.get(dungeon).resetExploration(player.getUUID());
        }
        endExploration(player.getUUID());
    }

    private static void endExploration(UUID id) {
        ServerLevel dungeon = TRACKED_LEVELS.remove(id);
        if (dungeon != null && dungeon.dimension().equals(DungeonDimensions.DUNGEON)) {
            DungeonSavedData.get(dungeon).resetExploration(id);
        }
        LAST_POSITIONS.remove(id);
        ServerBossEvent bar = BARS.remove(id);
        LAST_SHOWN.remove(id);
        LAST_HUD_TEXT.remove(id);
        LAST_PROGRESS.remove(id);
        if (bar != null) bar.setVisible(false);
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

    private static void updateBar(ServerPlayer player, DungeonSavedData.DepthProgress progress, double multiplier) {
        UUID id = player.getUUID();
        ServerBossEvent bar = BARS.computeIfAbsent(id, ignored -> new ServerBossEvent(
                id, Component.literal("Depth 1 | Depth Points to Next Depth: 0/5 | Exploration Distance: 0/100 Blocks"),
                BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS));
        String hud = formatHud(progress, multiplier);
        if (!hud.equals(LAST_HUD_TEXT.get(id))) {
            bar.setName(Component.literal(hud));
            LAST_HUD_TEXT.put(id, hud);
            LAST_SHOWN.put(id, progress.level());
        }
        if (player.tickCount % 10 == 0 || !LAST_PROGRESS.containsKey(id)) {
            float progressValue = (float) Math.max(0.0D,
                    Math.min(1.0D, progress.traveledBlocks() / blocksRequiredForPoint(multiplier)));
            if (!Float.valueOf(progressValue).equals(LAST_PROGRESS.get(id))) {
                bar.setProgress(progressValue);
                LAST_PROGRESS.put(id, progressValue);
            }
        }
        bar.addPlayer(player);
        bar.setVisible(true);
    }

    private static void removeBar(ServerPlayer player) {
        ServerBossEvent bar = BARS.get(player.getUUID());
        if (bar != null) bar.removePlayer(player);
    }

    public static void onDisconnect(ServerPlayer player) { endExploration(player); }

    static void clearForGameTest() {
        BARS.clear(); LAST_SHOWN.clear(); LAST_HUD_TEXT.clear(); LAST_PROGRESS.clear();
        LAST_POSITIONS.clear(); TRACKED_LEVELS.clear();
    }
    static int depthForGameTest(ServerPlayer player) { return getDepth(player); }
    static void updateBarForGameTest(ServerPlayer player, int depth) {
        if (player.level() instanceof ServerLevel dungeon) {
            DungeonSavedData.get(dungeon).setDepth(player.getUUID(), depth);
            updateBar(player, DungeonSavedData.get(dungeon).getDepthProgress(player.getUUID()),
                    DungeonSavedData.get(dungeon).getDepthMultiplier(player.getUUID()));
        }
    }
    static int shownDepthForGameTest(UUID id) { return LAST_SHOWN.getOrDefault(id, 0); }
    static boolean hasIndependentBossBarsForGameTest(UUID first, UUID second) {
        ServerBossEvent firstBar = first == null ? null : BARS.get(first);
        ServerBossEvent secondBar = second == null ? null : BARS.get(second);
        return firstBar != null && secondBar != null && firstBar != secondBar;
    }
    static void refreshBarForGameTest(ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel dungeon)) return;
        UUID id = player.getUUID();
        DungeonSavedData saved = DungeonSavedData.get(dungeon);
        updateBar(player, saved.getDepthProgress(id), saved.getDepthMultiplier(id));
    }
    static BossEvent.BossBarColor bossBarColorForGameTest() { return BossEvent.BossBarColor.GREEN; }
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
