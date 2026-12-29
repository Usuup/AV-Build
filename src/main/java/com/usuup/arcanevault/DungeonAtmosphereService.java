package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Maintains a short Dungeon-owned Darkness effect with a bounded periodic refresh. */
public final class DungeonAtmosphereService {
    public static final int DARKNESS_DURATION_TICKS = 200;
    public static final int DARKNESS_REFRESH_INTERVAL_TICKS = 100;
    private static final Set<UUID> ACTIVE_PLAYERS = new HashSet<>();
    private static final Map<UUID, Long> NEXT_REFRESH_TICK = new HashMap<>();

    private DungeonAtmosphereService() { }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Set<UUID> present = new HashSet<>();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                UUID id = player.getUUID();
                if (player.isAlive() && player.level().dimension().equals(DungeonDimensions.DUNGEON)) {
                    present.add(id);
                    long now = player.level().getGameTime();
                    if (ACTIVE_PLAYERS.add(id) || now >= NEXT_REFRESH_TICK.getOrDefault(id, Long.MIN_VALUE)) {
                        applyDarkness(player);
                        NEXT_REFRESH_TICK.put(id, now + DARKNESS_REFRESH_INTERVAL_TICKS);
                    }
                } else {
                    ACTIVE_PLAYERS.remove(id);
                    NEXT_REFRESH_TICK.remove(id);
                    // Do not remove MobEffects.DARKNESS here: another system may own a concurrent
                    // Darkness instance. The Dungeon pulse expires naturally within ten seconds.
                }
            }
            ACTIVE_PLAYERS.removeIf(id -> !present.contains(id));
            NEXT_REFRESH_TICK.keySet().removeIf(id -> !present.contains(id));
        });
    }

    public static void onPlayerEnter(ServerPlayer player) {
        if (player == null || !player.level().dimension().equals(DungeonDimensions.DUNGEON)) return;
        UUID id = player.getUUID();
        ACTIVE_PLAYERS.add(id);
        applyDarkness(player);
        NEXT_REFRESH_TICK.put(id, player.level().getGameTime() + DARKNESS_REFRESH_INTERVAL_TICKS);
    }

    public static void onRespawn(ServerPlayer player) {
        if (player == null) return;
        ACTIVE_PLAYERS.remove(player.getUUID());
        NEXT_REFRESH_TICK.remove(player.getUUID());
        if (player.level().dimension().equals(DungeonDimensions.DUNGEON)) onPlayerEnter(player);
    }

    public static void onDisconnect(ServerPlayer player) {
        if (player == null) return;
        ACTIVE_PLAYERS.remove(player.getUUID());
        NEXT_REFRESH_TICK.remove(player.getUUID());
        // The active effect is intentionally allowed to expire naturally to avoid erasing
        // a Darkness effect concurrently applied by another gameplay system.
    }

    private static void applyDarkness(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, DARKNESS_DURATION_TICKS, 0, false, false, true));
    }

    static float dimensionAmbientLightForGameTest() {
        try (InputStream stream = DungeonAtmosphereConfig.class.getResourceAsStream(
                "/data/arcanevault/dimension_type/dungeon.json")) {
            if (stream == null) return Float.NaN;
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(reader).getAsJsonObject().get("ambient_light").getAsFloat();
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to read the packaged Dungeon dimension type resource for GameTest.", exception);
        }
    }

    static boolean usesPeriodicPulseForGameTest() { return true; }
    static int darknessDurationForGameTest() { return DARKNESS_DURATION_TICKS; }
    static int darknessRefreshIntervalForGameTest() { return DARKNESS_REFRESH_INTERVAL_TICKS; }
    static boolean shouldRefreshDarknessForGameTest(long now, long nextRefresh) { return now >= nextRefresh; }
}
