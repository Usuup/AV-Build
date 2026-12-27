package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Per-player persistent Dungeon Depth and personal boss-bar presentation. */
public final class DungeonProgressionService {
    private static final int BLOCKS_PER_DEPTH = 256;
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
    private static final Map<UUID, Integer> LAST_SHOWN = new HashMap<>();
    private static final Map<UUID, Float> LAST_PROGRESS = new HashMap<>();

    private DungeonProgressionService() { }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (!player.isAlive() || !player.level().dimension().equals(DungeonDimensions.DUNGEON)) {
                    removeBar(player);
                    continue;
                }
                int distanceDepth = 1 + (int) Math.floor(Math.hypot(player.getX(), player.getZ()) / BLOCKS_PER_DEPTH);
                int depth = Math.max(getDepth(player), distanceDepth);
                if (depth != getDepth(player)) setDepth(player, depth);
                updateBar(player, depth);
            }
        });
    }

    /** Marketplace read hook: returns this player's persisted Depth, starting at 1. */
    public static int getDepth(ServerPlayer player) {
        if (player == null) return 1;
        ServerLevel dungeon = player.serverLevel().getServer().getLevel(DungeonDimensions.DUNGEON);
        return dungeon == null ? 1 : DungeonSavedData.get(dungeon).getDepth(player.getUUID());
    }

    /** Marketplace update hook: absolute Depth update, clamped to the valid unbounded positive range. */
    public static boolean setDepth(ServerPlayer player, int depth) {
        if (player == null) return false;
        ServerLevel dungeon = player.serverLevel().getServer().getLevel(DungeonDimensions.DUNGEON);
        if (dungeon == null) return false;
        int safe = Math.max(1, depth);
        boolean changed = DungeonSavedData.get(dungeon).setDepth(player.getUUID(), safe);
        if (changed) updateBar(player, safe);
        return changed;
    }

    /** Marketplace update hook: additive Depth progression; integer overflow is safely saturated. */
    public static int addDepth(ServerPlayer player, int amount) {
        if (player == null || amount <= 0) return getDepth(player);
        int current = getDepth(player);
        int next = current > Integer.MAX_VALUE - amount ? Integer.MAX_VALUE : current + amount;
        setDepth(player, next);
        return next;
    }

    private static void updateBar(ServerPlayer player, int depth) {
        UUID id = player.getUUID();
        ServerBossEvent bar = BARS.computeIfAbsent(id, ignored -> new ServerBossEvent(
                Component.literal("Depth 1"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS));
        if (!Integer.valueOf(depth).equals(LAST_SHOWN.get(id))) {
            bar.setName(Component.literal("Depth " + depth + "  •  UnboundDungeon"));
            LAST_SHOWN.put(id, depth);
        }
        if (player.tickCount % 10 == 0 || !LAST_PROGRESS.containsKey(id)) {
            double distance = Math.hypot(player.getX(), player.getZ());
            float progress = (float) ((distance % BLOCKS_PER_DEPTH) / BLOCKS_PER_DEPTH);
            if (!Float.valueOf(progress).equals(LAST_PROGRESS.get(id))) {
                bar.setProgress(progress);
                LAST_PROGRESS.put(id, progress);
            }
        }
        bar.addPlayer(player);
        bar.setVisible(true);
    }

    private static void removeBar(ServerPlayer player) {
        UUID id = player.getUUID();
        ServerBossEvent bar = BARS.get(id);
        if (bar != null) bar.removePlayer(player);
    }

    public static void onDisconnect(ServerPlayer player) {
        if (player == null) return;
        ServerBossEvent bar = BARS.remove(player.getUUID());
        LAST_SHOWN.remove(player.getUUID());
        LAST_PROGRESS.remove(player.getUUID());
        if (bar != null) bar.removePlayer(player);
    }

    static void clearForGameTest() { BARS.clear(); LAST_SHOWN.clear(); LAST_PROGRESS.clear(); }
    static int depthForGameTest(ServerPlayer player) { return getDepth(player); }
    static void updateBarForGameTest(ServerPlayer player) { updateBar(player, getDepth(player)); }
    static int shownDepthForGameTest(UUID id) { return LAST_SHOWN.getOrDefault(id, 0); }
}
