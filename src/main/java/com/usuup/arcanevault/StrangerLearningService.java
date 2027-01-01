package com.usuup.arcanevault;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Samples combat actions the Stranger can actually observe during an encounter. */
public final class StrangerLearningService {
    private static final Map<UUID, Integer> LAST_PARRY_COUNTS = new HashMap<>();
    private static final Map<UUID, Float> LAST_HEALTH = new HashMap<>();

    private StrangerLearningService() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(StrangerLearningService::tick);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
            if (entity instanceof StrangerEntity
                    && source.getEntity() instanceof ServerPlayer attacker
                    && !blocked && damageTaken > 0.0F
                    && attacker.level().dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) {
                boolean ranged = source.getDirectEntity() != attacker;
                observeHit(attacker, ranged);
            }

            if (entity instanceof ServerPlayer player && !blocked && damageTaken > 0.0F) {
                LAST_HEALTH.put(player.getUUID(), player.getHealth());
            }
        });
    }

    /** A hit is counted only when it actually damages The Stranger. */
    static void observeHit(ServerPlayer attacker, boolean ranged) {
        if (!attacker.level().dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) return;
        StrangerLearningSavedData data = StrangerLearningSavedData.get(attacker.level().getServer());
        StrangerLearningSavedData.Profile old = data.profile(attacker.getUUID());
        data.saveProfile(attacker.getUUID(), old.observe(
                ranged ? 0 : 1, ranged ? 1 : 0, 0, 0, 0, 0, attacker.getHealth()));
    }

    private static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.level().dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) continue;
            boolean bossNearby = !player.level().getEntitiesOfClass(StrangerEntity.class,
                    player.getBoundingBox().inflate(40.0D), StrangerEntity::isAlive).isEmpty();
            if (!bossNearby || player.tickCount % 20 != 0) continue;

            StrangerLearningSavedData data = StrangerLearningSavedData.get(server);
            StrangerLearningSavedData.Profile old = data.profile(player.getUUID());

            // These are actions visible in the current fight, not equipment/inventory inspection.
            int shield = player.isBlocking() ? 1 : 0;
            int jump = player.getDeltaMovement().y > 0.08D ? 1 : 0;

            int parry = 0;
            var oath = OathstrikeSavedData.get(server);
            if (oath != null) {
                int current = oath.get(player.getUUID()).parryCount;
                int previous = LAST_PARRY_COUNTS.getOrDefault(player.getUUID(), current);
                parry = Math.max(0, current - previous);
                LAST_PARRY_COUNTS.put(player.getUUID(), current);
            }

            float previousHealth = LAST_HEALTH.getOrDefault(player.getUUID(), player.getHealth());
            int healing = player.getHealth() > previousHealth + 0.5F ? 1 : 0;
            LAST_HEALTH.put(player.getUUID(), player.getHealth());

            data.saveProfile(player.getUUID(), old.observe(
                    0, 0, shield, jump, parry, healing, player.getHealth()));
        }
    }

    public static void clear() {
        LAST_PARRY_COUNTS.clear();
        LAST_HEALTH.clear();
    }
}
