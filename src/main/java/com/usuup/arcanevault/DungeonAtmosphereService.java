package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.Identifier;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Applies Dungeon Darkness once per entry; the long-lived effect is never periodically pulsed. */
public final class DungeonAtmosphereService {
    public static final int DARKNESS_DURATION_TICKS = Integer.MAX_VALUE;
    private static final Set<UUID> ACTIVE_PLAYERS = new HashSet<>();

    private DungeonAtmosphereService() { }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Set<UUID> present = new HashSet<>();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                UUID id = player.getUUID();
                if (player.isAlive() && player.level().dimension().equals(DungeonDimensions.DUNGEON)) {
                    present.add(id);
                    if (ACTIVE_PLAYERS.add(id)) applyDarkness(player);
                } else if (ACTIVE_PLAYERS.remove(id)) {
                    player.removeEffect(MobEffects.DARKNESS);
                }
            }
            ACTIVE_PLAYERS.removeIf(id -> !present.contains(id));
        });
    }

    public static void onPlayerEnter(ServerPlayer player) {
        if (player == null || !player.level().dimension().equals(DungeonDimensions.DUNGEON)) return;
        ACTIVE_PLAYERS.add(player.getUUID());
        applyDarkness(player);
    }

    public static void onRespawn(ServerPlayer player) {
        if (player == null) return;
        ACTIVE_PLAYERS.remove(player.getUUID());
        if (player.level().dimension().equals(DungeonDimensions.DUNGEON)) onPlayerEnter(player);
    }

    public static void onDisconnect(ServerPlayer player) {
        if (player == null) return;
        ACTIVE_PLAYERS.remove(player.getUUID());
        if (player.level().dimension().equals(DungeonDimensions.DUNGEON)) player.removeEffect(MobEffects.DARKNESS);
    }

    private static void applyDarkness(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, DARKNESS_DURATION_TICKS, 0, false, false, true));
    }

    static float dimensionAmbientLightForGameTest(MinecraftServer server) {
        var resource = server.getResourceManager().getResource(
                Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dimension_type/dungeon.json"));
        if (resource.isEmpty()) return Float.NaN;
        try (InputStreamReader reader = new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject().get("ambient_light").getAsFloat();
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to read the Dungeon dimension type resource for GameTest.", exception);
        }
    }

    static boolean usesPeriodicPulseForGameTest() { return false; }
    static int darknessDurationForGameTest() { return DARKNESS_DURATION_TICKS; }
}
