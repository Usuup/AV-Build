package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Recurring atmosphere effects while players explore the UnboundDungeon. */
public final class DungeonAtmosphereService {
    public static final int DARKNESS_DURATION_TICKS = 200;
    public static final int DARKNESS_INTERVAL_TICKS = 600;
    public static final int BLINDNESS_DURATION_TICKS = 100;
    public static final int BLINDNESS_INTERVAL_TICKS = 100;

    private static final Map<UUID, Long> NEXT_DARKNESS_TICK = new HashMap<>();
    private static final Map<UUID, Long> NEXT_BLINDNESS_TICK = new HashMap<>();

    private DungeonAtmosphereService() { }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Set<UUID> active = new HashSet<>();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (!player.isAlive() || !player.level().dimension().equals(DungeonDimensions.DUNGEON)) continue;

                UUID id = player.getUUID();
                active.add(id);
                long now = player.level().getGameTime();

                if (isRefreshDue(now, NEXT_DARKNESS_TICK.getOrDefault(id, Long.MIN_VALUE))) {
                    player.addEffect(new MobEffectInstance(
                            MobEffects.DARKNESS, DARKNESS_DURATION_TICKS, 0, false, false, true));
                    NEXT_DARKNESS_TICK.put(id, now + DARKNESS_INTERVAL_TICKS);
                }

                if (isRefreshDue(now, NEXT_BLINDNESS_TICK.getOrDefault(id, Long.MIN_VALUE))) {
                    player.addEffect(new MobEffectInstance(
                            MobEffects.BLINDNESS, BLINDNESS_DURATION_TICKS, 0, false, false, true));
                    NEXT_BLINDNESS_TICK.put(id, now + BLINDNESS_INTERVAL_TICKS);
                }
            }
            NEXT_DARKNESS_TICK.keySet().removeIf(id -> !active.contains(id));
            NEXT_BLINDNESS_TICK.keySet().removeIf(id -> !active.contains(id));
        });
    }

    private static boolean isRefreshDue(long now, long nextTick) {
        return now >= nextTick;
    }

    static boolean shouldRefreshForGameTest(long now, long nextTick) {
        return isRefreshDue(now, nextTick);
    }
}
