package com.usuup.arcanevault;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.tags.ItemTags;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Samples only visible player combat behavior while The Stranger is active nearby. */
public final class StrangerLearningService {
    private static final Map<UUID, Integer> LAST_PARRY_COUNTS = new HashMap<>();
    private static final Map<UUID, Float> LAST_HEALTH = new HashMap<>();

    private StrangerLearningService() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(StrangerLearningService::tick);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
            if (entity instanceof ServerPlayer player && !blocked && damageTaken > 0.0F) {
                LAST_HEALTH.put(player.getUUID(), player.getHealth());
            }
        });
    }

    private static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.level().dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) continue;
            boolean bossNearby = !player.level().getEntitiesOfClass(StrangerEntity.class,
                    player.getBoundingBox().inflate(40.0D), StrangerEntity::isAlive).isEmpty();
            if (!bossNearby || player.tickCount % 20 != 0) continue;

            StrangerLearningSavedData data = StrangerLearningSavedData.get(server);
            StrangerLearningSavedData.Profile old = data.profile(player.getUUID());

            int melee = player.getMainHandItem().is(ItemTags.SWORDS)
                    || player.getMainHandItem().is(ItemTags.AXES) ? 1 : 0;
            int ranged = player.getMainHandItem().is(Items.BOW)
                    || player.getMainHandItem().is(Items.CROSSBOW) ? 1 : 0;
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

            data.saveProfile(player.getUUID(), old.observe(melee, ranged, shield, jump, parry, healing, player.getHealth()));
        }
    }

    public static void clear() {
        LAST_PARRY_COUNTS.clear();
        LAST_HEALTH.clear();
    }
}
