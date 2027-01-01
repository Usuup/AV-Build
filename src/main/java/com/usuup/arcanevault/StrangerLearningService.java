package com.usuup.arcanevault;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Samples actual hits and visible defensive/movement behavior during a Stranger encounter. */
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
                observeHit(attacker, source.getDirectEntity() != attacker);
            }
            if (entity instanceof ServerPlayer player && !blocked && damageTaken > 0.0F) {
                LAST_HEALTH.put(player.getUUID(), player.getHealth());
            }
        });
    }

    /** Melee/ranged counts come only from successful damage to The Stranger. */
    static void observeHit(ServerPlayer attacker, boolean ranged) {
        if (!attacker.level().dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) return;
        StrangerLearningSavedData data = StrangerLearningSavedData.get(attacker.level().getServer());
        StrangerLearningSavedData.Profile old = data.profile(attacker.getUUID());
        data.saveProfile(attacker.getUUID(), old.observe(
                ranged ? 0 : 1, ranged ? 1 : 0, 0, 0, 0, 0, 0, 0, attacker.getHealth()));
    }

    private static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.level().dimension().equals(ElsewhereContent.ELSEWHERE_KEY)
                    || player.tickCount % 20 != 0) continue;

            StrangerEntity nearestBoss = null;
            double nearestDistance = Double.MAX_VALUE;
            for (StrangerEntity candidate : player.level().getEntitiesOfClass(
                    StrangerEntity.class, player.getBoundingBox().inflate(40.0D), StrangerEntity::isAlive)) {
                double distance = player.distanceToSqr(candidate);
                if (distance < nearestDistance) {
                    nearestDistance = distance;
                    nearestBoss = candidate;
                }
            }
            if (nearestBoss == null) continue;

            StrangerLearningSavedData data = StrangerLearningSavedData.get(server);
            StrangerLearningSavedData.Profile old = data.profile(player.getUUID());

            int shield = player.isBlocking() ? 1 : 0;
            int jump = player.getDeltaMovement().y > 0.08D ? 1 : 0;

            Vec3 toBoss = nearestBoss.position().subtract(player.position());
            Vec3 horizontalToBoss = new Vec3(toBoss.x, 0.0D, toBoss.z);
            Vec3 movement = new Vec3(player.getDeltaMovement().x, 0.0D, player.getDeltaMovement().z);
            double movementSpeed = movement.length();
            double movementTowardBoss = 1.0D;
            if (movementSpeed > 0.05D && horizontalToBoss.lengthSqr() > 1.0E-6D) {
                movementTowardBoss = movement.normalize().dot(horizontalToBoss.normalize());
            }

            int spacing = nearestDistance >= 64.0D && nearestDistance <= 576.0D
                    && movementTowardBoss < -0.25D ? 1 : 0;
            int dodge = nearestDistance < 64.0D && movementSpeed > 0.12D
                    && Math.abs(movementTowardBoss) < 0.65D ? 1 : 0;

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
                    0, 0, shield, jump, parry, healing, spacing, dodge, player.getHealth()));
        }
    }

    public static void clear() {
        LAST_PARRY_COUNTS.clear();
        LAST_HEALTH.clear();
    }
}
