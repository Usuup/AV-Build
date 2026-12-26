package com.usuup.arcanevault;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Applies vanilla mob-griefing restrictions only while an entity in the UnboundDungeon is ticking.
 * The server-wide gamerule is never mutated.
 */
public final class DungeonMobGriefingService {
    private static final ThreadLocal<Deque<Entity>> ENTITY_TICK_STACK =
            ThreadLocal.withInitial(ArrayDeque::new);

    private DungeonMobGriefingService() { }

    public static void beginEntityTick(Entity entity) {
        ENTITY_TICK_STACK.get().push(entity);
    }

    public static void endEntityTick(Entity entity) {
        Deque<Entity> stack = ENTITY_TICK_STACK.get();
        if (!stack.isEmpty() && stack.peek() == entity) {
            stack.pop();
        } else {
            stack.removeFirstOccurrence(entity);
        }
        if (stack.isEmpty()) ENTITY_TICK_STACK.remove();
    }

    public static boolean shouldSuppressCurrentRule(GameRule<?> rule) {
        Deque<Entity> stack = ENTITY_TICK_STACK.get();
        Entity entity = stack.peek();
        if (entity == null) return false;

        boolean mobEntity = entity instanceof Mob;
        boolean mobOwnedProjectile = entity instanceof Projectile projectile
                && projectile.getOwner() instanceof Mob;
        return shouldSuppressRule(entity.level().dimension(), rule, mobEntity, mobOwnedProjectile);
    }

    private static boolean shouldSuppressRule(ResourceKey<Level> dimension, GameRule<?> rule,
            boolean mobEntity, boolean mobOwnedProjectile) {
        if (!DungeonDimensions.DUNGEON.equals(dimension)) return false;
        return (rule == GameRules.MOB_GRIEFING && (mobEntity || mobOwnedProjectile))
                || (rule == GameRules.PROJECTILES_CAN_BREAK_BLOCKS && mobOwnedProjectile);
    }

    static boolean shouldSuppressRuleForGameTest(ResourceKey<Level> dimension, GameRule<?> rule,
            boolean mobEntity, boolean mobOwnedProjectile) {
        return shouldSuppressRule(dimension, rule, mobEntity, mobOwnedProjectile);
    }
}
