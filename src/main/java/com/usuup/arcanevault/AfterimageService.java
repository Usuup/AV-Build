package com.usuup.arcanevault;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Replays the previous enchanted hit as a delayed afterimage. It does not spawn
 * a combat entity or AI; the original attacker and target remain authoritative.
 */
public final class AfterimageService {
    private static final int DELAY_TICKS = 4;
    private static final int RESET_AFTER_IDLE_TICKS = 40;
    private static final ThreadLocal<Boolean> REPLAYING = ThreadLocal.withInitial(() -> false);
    private static final Map<ServerLevel, List<Echo>> PENDING = new java.util.WeakHashMap<>();
    private static final Map<UUID, Sequence> SEQUENCES = new HashMap<>();

    private AfterimageService() {}

    public static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, baseDamage, damageTaken, blocked) -> {
            if (REPLAYING.get() || blocked || damageTaken <= 0.0F
                    || !(source.getEntity() instanceof LivingEntity attacker)
                    || !(attacker.level() instanceof ServerLevel level)) return;
            int enchantmentLevel = CombatEnchantmentLevels.getLevel(
                    attacker.getMainHandItem(), CombatEnchantmentKeys.AFTERIMAGE);
            if (enchantmentLevel <= 0) return;

            long now = level.getGameTime();
            Sequence previous = SEQUENCES.get(attacker.getUUID());
            int step = previous == null || now - previous.lastAttackTick > RESET_AFTER_IDLE_TICKS
                    ? 1 : Math.min(10, previous.step + 1);
            SEQUENCES.put(attacker.getUUID(), new Sequence(step, now));
            float multiplier = getDamageMultiplier(step);
            PENDING.computeIfAbsent(level, ignored -> new ArrayList<>()).add(new Echo(
                    now + DELAY_TICKS, attacker.getUUID(), victim.getUUID(),
                    attacker.position(), victim.position(), Math.max(0.0F, baseDamage), multiplier));
        });
        ServerTickEvents.END_SERVER_TICK.register(AfterimageService::tick);
    }

    static float getDamageMultiplier(int sequenceStep) {
        return Math.max(0.0F, 1.0F - Math.min(10, Math.max(0, sequenceStep)) * 0.1F);
    }

    private static void tick(MinecraftServer server) {
        for (ServerLevel level : server.getAllLevels()) {
            List<Echo> echoes = PENDING.get(level);
            if (echoes == null || echoes.isEmpty()) continue;
            long now = level.getGameTime();
            Iterator<Echo> iterator = echoes.iterator();
            while (iterator.hasNext()) {
                Echo echo = iterator.next();
                if (now < echo.dueTick) continue;
                iterator.remove();
                EntityPair pair = resolve(level, echo);
                if (pair == null) continue;

                // A short, delayed silhouette sweeps from the original attack
                // position toward the target; no independent pathfinder/AI exists.
                level.sendParticles(ParticleTypes.SMOKE, echo.from.x, echo.from.y + 0.9D,
                        echo.from.z, 10, 0.22D, 0.45D, 0.22D, 0.01D);
                Vec3 delta = echo.to.subtract(echo.from);
                for (int i = 1; i <= 8; i++) {
                    Vec3 point = echo.from.add(delta.scale(i / 8.0D));
                    level.sendParticles(ParticleTypes.PORTAL, point.x, point.y + 0.8D,
                            point.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
                }
                if (echo.multiplier <= 0.0F || !pair.victim.isAlive()) continue;

                DamageSource replaySource = pair.attacker instanceof Player player
                        ? player.damageSources().playerAttack(player)
                        : pair.attacker.damageSources().mobAttack(pair.attacker);
                REPLAYING.set(true);
                try {
                    pair.victim.hurtServer(level, replaySource, echo.damage * echo.multiplier);
                } finally {
                    REPLAYING.set(false);
                }
            }
            if (echoes.isEmpty()) PENDING.remove(level);
        }
        long now = server.overworld().getGameTime();
        SEQUENCES.entrySet().removeIf(entry -> now - entry.getValue().lastAttackTick > 1200L);
    }

    private static EntityPair resolve(ServerLevel level, Echo echo) {
        if (!(level.getEntity(echo.attackerId) instanceof LivingEntity attacker)
                || !(level.getEntity(echo.victimId) instanceof LivingEntity victim)
                || !attacker.isAlive() || !victim.isAlive()) return null;
        return new EntityPair(attacker, victim);
    }

    private record Sequence(int step, long lastAttackTick) {}
    private record EntityPair(LivingEntity attacker, LivingEntity victim) {}
    private record Echo(long dueTick, UUID attackerId, UUID victimId, Vec3 from, Vec3 to,
                        float damage, float multiplier) {}
}
