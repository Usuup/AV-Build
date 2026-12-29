package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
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

/** Session-scoped per-player Dungeon Depth progression and vanilla Boss Bar presentation. */
public final class DungeonProgressionService {
    private static final Map<UUID, Integer> LAST_SHOWN = new HashMap<>();
    private static final Map<UUID, String> LAST_HUD_TEXT = new HashMap<>();
    private static final Map<UUID, ServerBossEvent> BOSS_BARS = new HashMap<>();
    private static final Map<UUID, ServerLevel> TRACKED_LEVELS = new HashMap<>();
    private static final Map<UUID, Long> RUN_START_TICKS = new HashMap<>();
    public static final long DIFFICULTY_INTERVAL_TICKS = 12_000L;
    public static final int LEVELS_PER_DIFFICULTY_STAGE = 2;
    public static final int DISTANCE_PROGRESS_BLOCK_INTERVAL = 100;

    private DungeonProgressionService() { }

    public static void register() {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> clearForGameTest());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Set<UUID> active = new HashSet<>();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                UUID id = player.getUUID();
                if (!player.isAlive() || !player.level().dimension().equals(DungeonDimensions.DUNGEON)
                        || !(player.level() instanceof ServerLevel dungeon)) {
                    if (TRACKED_LEVELS.containsKey(id)) endExploration(id);
                    else hideHud(player);
                    continue;
                }
                active.add(id);
                if (DungeonService.isChecking(player)) {
                    if (player.tickCount % 20 == 0)
                        syncCheckingHud(player, DungeonService.remainingCheckingTicks(player));
                    continue;
                }
                if (DungeonResetService.isResetting(dungeon)) {
                    TRACKED_LEVELS.put(id, dungeon);
                    continue;
                }
                if (TRACKED_LEVELS.get(id) != dungeon || !RUN_START_TICKS.containsKey(id)) {
                    beginExploration(dungeon, player);
                } else {
                    DungeonSavedData.DepthProgress progress = awardDistanceProgress(dungeon, player);
                    if (player.tickCount % 20 == 0) updateHud(player, progress);
                }
            }
            for (UUID id : new ArrayList<>(TRACKED_LEVELS.keySet()))
                if (!active.contains(id)) endExploration(id);
        });
    }

    public static int getDepth(ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel dungeon)
                || !dungeon.dimension().equals(DungeonDimensions.DUNGEON)) return 1;
        return getDepth(dungeon, player.getUUID());
    }

    public static boolean setDepth(ServerPlayer player, int depth) {
        if (player == null || !(player.level() instanceof ServerLevel dungeon)
                || !dungeon.dimension().equals(DungeonDimensions.DUNGEON)) return false;
        boolean changed = setDepth(dungeon, player.getUUID(), depth);
        if (changed) updateHud(player, DungeonSavedData.get(dungeon).getDepthProgress(player.getUUID()));
        return changed;
    }

    public static int getDepth(ServerLevel dungeon, UUID playerId) {
        return dungeon == null || playerId == null ? 1 : DungeonSavedData.get(dungeon).getDepth(playerId);
    }

    public static boolean setDepth(ServerLevel dungeon, UUID playerId, int depth) {
        if (dungeon == null || playerId == null) return false;
        boolean changed = DungeonSavedData.get(dungeon).setDepth(playerId, Math.max(1, depth));
        refreshOnlinePlayer(dungeon, playerId);
        return changed;
    }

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
        updateHud(player, DungeonSavedData.get(dungeon).getDepthProgress(player.getUUID()));
        return next;
    }

    public static boolean awardKillPoints(ServerPlayer player, int points) {
        if (player == null || !player.isAlive() || points <= 0
                || !(player.level() instanceof ServerLevel dungeon)
                || !dungeon.dimension().equals(DungeonDimensions.DUNGEON)
                || DungeonResetService.isResetting(dungeon)) return false;
        updateHud(player, addPoints(dungeon, player.getUUID(), points));
        return true;
    }

    static DungeonSavedData.DepthProgress addKillPointsForGameTest(ServerLevel dungeon, UUID playerId, int points) {
        return addPoints(dungeon, playerId, points);
    }

    private static DungeonSavedData.DepthProgress addPoints(ServerLevel dungeon, UUID playerId, int amount) {
        if (dungeon == null || playerId == null || amount <= 0)
            return dungeon == null ? new DungeonSavedData.DepthProgress(1, 0, 0.0D)
                    : DungeonSavedData.get(dungeon).getDepthProgress(playerId);
        DungeonSavedData.DepthProgress current = DungeonSavedData.get(dungeon).getDepthProgress(playerId);
        return addPoints(dungeon, playerId, amount, current.traveledBlocks());
    }

    private static DungeonSavedData.DepthProgress addPoints(ServerLevel dungeon, UUID playerId,
                                                              int amount, double maxDistanceMilestone) {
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
        saved.setDepthProgress(playerId, level, (int) Math.min(Integer.MAX_VALUE, points),
                Math.max(current.traveledBlocks(), maxDistanceMilestone));
        return saved.getDepthProgress(playerId);
    }

    /** Awards one point for each newly reached 100-block radial milestone from the Dungeon spawn. */
    private static DungeonSavedData.DepthProgress awardDistanceProgress(ServerLevel dungeon, ServerPlayer player) {
        if (dungeon == null || player == null || player.level() != dungeon)
            return new DungeonSavedData.DepthProgress(1, 0, 0.0D);
        double originX = DungeonGenerator.GRID_ORIGIN.getX() + 0.5D;
        double originZ = DungeonGenerator.GRID_ORIGIN.getZ() + 0.5D;
        double radialDistance = Math.hypot(player.getX() - originX, player.getZ() - originZ);
        return awardDistanceProgress(dungeon, player.getUUID(), radialDistance);
    }

    private static DungeonSavedData.DepthProgress awardDistanceProgress(ServerLevel dungeon, UUID playerId,
                                                                          double radialDistance) {
        if (dungeon == null || playerId == null || !Double.isFinite(radialDistance) || radialDistance < 0.0D)
            return dungeon == null ? new DungeonSavedData.DepthProgress(1, 0, 0.0D)
                    : DungeonSavedData.get(dungeon).getDepthProgress(playerId);
        DungeonSavedData.DepthProgress current = DungeonSavedData.get(dungeon).getDepthProgress(playerId);
        long reachedMilestone = (long) Math.floor(radialDistance / DISTANCE_PROGRESS_BLOCK_INTERVAL);
        long previousMilestone = (long) Math.floor(current.traveledBlocks() / DISTANCE_PROGRESS_BLOCK_INTERVAL);
        if (reachedMilestone <= previousMilestone) return current;
        long newlyReached = reachedMilestone - previousMilestone;
        int points = (int) Math.min(Integer.MAX_VALUE, newlyReached);
        double maxDistanceMilestone = reachedMilestone * (double) DISTANCE_PROGRESS_BLOCK_INTERVAL;
        return addPoints(dungeon, playerId, points, maxDistanceMilestone);
    }

    static DungeonSavedData.DepthProgress awardDistanceProgressForGameTest(ServerLevel dungeon, UUID playerId,
                                                                             double radialDistance) {
        return awardDistanceProgress(dungeon, playerId, radialDistance);
    }

    public static double getDepthMultiplier(ServerLevel dungeon, UUID playerId) {
        return dungeon == null ? 1.0D : DungeonSavedData.get(dungeon).getDepthMultiplier(playerId);
    }

    public static boolean setDepthMultiplier(ServerLevel dungeon, UUID playerId, double multiplier) {
        if (dungeon == null || playerId == null || !Double.isFinite(multiplier)) return false;
        boolean changed = DungeonSavedData.get(dungeon).setDepthMultiplier(playerId,
                Math.max(0.1D, Math.min(10.0D, multiplier)));
        if (changed) refreshOnlinePlayer(dungeon, playerId);
        return changed;
    }

    private static void refreshOnlinePlayer(ServerLevel dungeon, UUID playerId) {
        ServerPlayer player = dungeon.getServer().getPlayerList().getPlayer(playerId);
        if (player != null && player.level() == dungeon)
            updateHud(player, DungeonSavedData.get(dungeon).getDepthProgress(playerId));
    }

    public static void beginExploration(ServerLevel dungeon, ServerPlayer player) {
        if (dungeon == null || player == null) return;
        UUID id = player.getUUID();
        DungeonSavedData saved = DungeonSavedData.get(dungeon);
        saved.beginExploration(id);
        TRACKED_LEVELS.put(id, dungeon);
        RUN_START_TICKS.put(id, dungeon.getGameTime());
        updateHud(player, saved.getDepthProgress(id));
    }

    public static void endExploration(ServerPlayer player) {
        if (player == null) return;
        endExploration(player.getUUID());
        hideHud(player);
    }

    private static void endExploration(UUID id) {
        ServerLevel dungeon = TRACKED_LEVELS.remove(id);
        if (dungeon != null && dungeon.dimension().equals(DungeonDimensions.DUNGEON)) {
            DungeonSavedData.get(dungeon).resetExploration(id);
            ServerPlayer player = dungeon.getServer().getPlayerList().getPlayer(id);
            if (player != null) hideHud(player);
            else removeBossBar(id);
        } else removeBossBar(id);
        RUN_START_TICKS.remove(id);
        clearPlayerPresentation(id);
    }

    private static void clearPlayerPresentation(UUID id) {
        LAST_SHOWN.remove(id);
        LAST_HUD_TEXT.remove(id);
    }

    private static long elapsedTicks(ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel dungeon)) return 0L;
        long now = dungeon.getGameTime();
        long start = RUN_START_TICKS.computeIfAbsent(player.getUUID(), ignored -> now);
        return Math.max(0L, now - start);
    }

    static long difficultyStageForElapsedTicks(long elapsedTicks) {
        return Math.max(0L, elapsedTicks) / DIFFICULTY_INTERVAL_TICKS + 1L;
    }

    static int encounterLevelForElapsedTicks(int depth, long elapsedTicks) {
        long safeDepth = Math.max(1L, depth);
        long completedStages = Math.max(0L, elapsedTicks) / DIFFICULTY_INTERVAL_TICKS;
        long bonus = completedStages > Integer.MAX_VALUE / LEVELS_PER_DIFFICULTY_STAGE
                ? Integer.MAX_VALUE : completedStages * LEVELS_PER_DIFFICULTY_STAGE;
        return (int) Math.min(Integer.MAX_VALUE, safeDepth + bonus);
    }

    public static int getDifficultyStage(ServerPlayer player) {
        return (int) Math.min(Integer.MAX_VALUE, difficultyStageForElapsedTicks(elapsedTicks(player)));
    }

    public static int getEncounterLevel(ServerPlayer player) {
        return encounterLevelForElapsedTicks(getDepth(player), elapsedTicks(player));
    }

    private static String formatElapsedTime(long ticks) {
        long seconds = Math.max(0L, ticks) / 20L;
        long hours = seconds / 3_600L;
        long minutes = (seconds / 60L) % 60L;
        long remainder = seconds % 60L;
        if (hours > 0L) return hours + ":" + twoDigits(minutes) + ":" + twoDigits(remainder);
        return twoDigits(seconds / 60L) + ":" + twoDigits(remainder);
    }

    private static String twoDigits(long value) { return value < 10L ? "0" + value : Long.toString(value); }

    public static int pointsRequiredForDepth(int level) {
        long safeLevel = Math.max(1L, level);
        int[] earlyDepthCosts = {8, 12, 18, 26, 35, 45, 57, 71, 86, 102};
        if (safeLevel <= earlyDepthCosts.length) return earlyDepthCosts[(int) safeLevel - 1];
        double beyondTen = safeLevel - 10.0D;
        double required = 102.0D + beyondTen * 18.0D + beyondTen * (beyondTen - 1.0D) / 2.0D;
        return (int) Math.min(Integer.MAX_VALUE, required);
    }

    private static String formatDepthProgress(DungeonSavedData.DepthProgress progress) {
        int required = pointsRequiredForDepth(progress.level());
        return "Depth " + progress.level() + " | Depth Points " + progress.points() + "/" + required;
    }

    private static ServerBossEvent getOrCreateBossBar(ServerPlayer player) {
        UUID id = player.getUUID();
        ServerBossEvent bossBar = BOSS_BARS.get(id);
        if (bossBar == null) {
            bossBar = new ServerBossEvent(UUID.randomUUID(), Component.literal("Depth"),
                    BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);
            bossBar.setCreateWorldFog(false);
            bossBar.setDarkenScreen(false);
            bossBar.setPlayBossMusic(false);
            bossBar.setVisible(true);
            BOSS_BARS.put(id, bossBar);
        }
        if (!bossBar.getPlayers().contains(player)) bossBar.addPlayer(player);
        return bossBar;
    }

    private static void showBossBar(ServerPlayer player, String title, float progress) {
        if (player == null) return;
        ServerBossEvent bossBar = getOrCreateBossBar(player);
        bossBar.setName(Component.literal(title));
        bossBar.setProgress(Math.max(0.0F, Math.min(1.0F, progress)));
        LAST_HUD_TEXT.put(player.getUUID(), title);
    }

    private static void updateHud(ServerPlayer player, DungeonSavedData.DepthProgress progress) {
        if (player == null || progress == null) return;
        UUID id = player.getUUID();
        String title = formatDepthProgress(progress)
                + " | Time " + formatElapsedTime(elapsedTicks(player));
        String previous = LAST_HUD_TEXT.get(id);
        LAST_SHOWN.put(id, progress.level());
        if (player.tickCount % 20 == 0 || !title.equals(previous) || !BOSS_BARS.containsKey(id)) {
            int required = pointsRequiredForDepth(progress.level());
            showBossBar(player, title, required <= 0 ? 0.0F : progress.points() / (float) required);
        }
    }

    public static void syncCheckingHud(ServerPlayer player, int remainingTicks) {
        if (player == null || !(player.level() instanceof ServerLevel dungeon)) return;
        DungeonSavedData.DepthProgress progress = DungeonSavedData.get(dungeon).getDepthProgress(player.getUUID());
        long seconds = (Math.max(0, remainingTicks) + 19L) / 20L;
        LAST_SHOWN.put(player.getUUID(), progress.level());
        showBossBar(player, "Checking Dungeon | " + seconds + "s", remainingTicks / 600.0F);
    }

    public static void syncResetHud(ServerPlayer player, int processed, int total) {
        if (player == null || !(player.level() instanceof ServerLevel dungeon)) return;
        int safeProcessed = Math.max(0, processed);
        int safeTotal = Math.max(0, total);
        LAST_SHOWN.put(player.getUUID(), DungeonSavedData.get(dungeon).getDepth(player.getUUID()));
        showBossBar(player, "Resetting | " + safeProcessed + "/" + safeTotal,
                safeTotal == 0 ? 0.0F : safeProcessed / (float) safeTotal);
    }

    public static void hideHud(ServerPlayer player) {
        if (player == null) return;
        removeBossBar(player.getUUID(), player);
        clearPlayerPresentation(player.getUUID());
    }

    private static void removeBossBar(UUID id) {
        ServerBossEvent bossBar = BOSS_BARS.remove(id);
        if (bossBar != null) bossBar.removeAllPlayers();
    }

    private static void removeBossBar(UUID id, ServerPlayer player) {
        ServerBossEvent bossBar = BOSS_BARS.remove(id);
        if (bossBar != null) bossBar.removePlayer(player);
    }

    public static void onDisconnect(ServerPlayer player) { endExploration(player); }

    static void clearForGameTest() {
        for (ServerBossEvent bossBar : BOSS_BARS.values()) bossBar.removeAllPlayers();
        BOSS_BARS.clear();
        LAST_SHOWN.clear();
        LAST_HUD_TEXT.clear();
        TRACKED_LEVELS.clear();
        RUN_START_TICKS.clear();
    }

    static int depthForGameTest(ServerPlayer player) { return getDepth(player); }

    static void updateHudForGameTest(ServerPlayer player, int depth) {
        if (player.level() instanceof ServerLevel dungeon) {
            DungeonSavedData.get(dungeon).setDepth(player.getUUID(), depth);
            RUN_START_TICKS.putIfAbsent(player.getUUID(), dungeon.getGameTime());
            TRACKED_LEVELS.put(player.getUUID(), dungeon);
            updateHud(player, DungeonSavedData.get(dungeon).getDepthProgress(player.getUUID()));
        }
    }

    static int shownDepthForGameTest(UUID id) { return LAST_SHOWN.getOrDefault(id, 0); }

    static boolean hasIndependentHudForGameTest(UUID first, UUID second) {
        return first != null && second != null && LAST_HUD_TEXT.containsKey(first)
                && LAST_HUD_TEXT.containsKey(second) && !LAST_HUD_TEXT.get(first).equals(LAST_HUD_TEXT.get(second));
    }

    static boolean hasBossBarForGameTest(UUID id) { return id != null && BOSS_BARS.containsKey(id); }

    static void refreshHudForGameTest(ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel dungeon)) return;
        RUN_START_TICKS.putIfAbsent(player.getUUID(), dungeon.getGameTime());
        updateHud(player, DungeonSavedData.get(dungeon).getDepthProgress(player.getUUID()));
    }

    static String shownHudForGameTest(UUID id) { return LAST_HUD_TEXT.getOrDefault(id, ""); }
    static int pointsRequiredForDepthForGameTest(int level) { return pointsRequiredForDepth(level); }
    static String formatHudForGameTest(DungeonSavedData.DepthProgress progress, double ignoredMultiplier) {
        return formatDepthProgress(progress);
    }
    static String formatHudForGameTest(int level, int points, double ignoredTravel, double ignoredMultiplier) {
        return formatDepthProgress(new DungeonSavedData.DepthProgress(level, points, 0.0D));
    }
    static long elapsedTicksForGameTest(ServerPlayer player) { return elapsedTicks(player); }
    static long difficultyStageForElapsedTicksForGameTest(long elapsedTicks) { return difficultyStageForElapsedTicks(elapsedTicks); }
    static int encounterLevelForElapsedTicksForGameTest(int depth, long elapsedTicks) {
        return encounterLevelForElapsedTicks(depth, elapsedTicks);
    }
}
