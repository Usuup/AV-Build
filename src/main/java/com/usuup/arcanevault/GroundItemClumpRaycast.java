package com.usuup.arcanevault;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Finds every nearby ItemEntity with an unobstructed eye-to-item-center line of sight. */
public final class GroundItemClumpRaycast {
    public static final double MAX_DISTANCE = 64.0D;
    private GroundItemClumpRaycast() {}

    public static List<ItemEntity> findTargets(Level level, Player player, float partialTick) {
        if (level == null || player == null || player.isRemoved()) return List.of();
        Vec3 eyePos = player.getEyePosition(partialTick);
        AABB searchBounds = new AABB(eyePos, eyePos).inflate(MAX_DISTANCE);
        ArrayList<ItemEntity> visible = new ArrayList<>();

        for (ItemEntity candidate : level.getEntitiesOfClass(ItemEntity.class, searchBounds,
                entity -> !entity.isRemoved() && !entity.getItem().isEmpty())) {
            Vec3 targetPos = candidate.position().add(0.0D, candidate.getBbHeight() * 0.5D, 0.0D);
            double targetDistance = eyePos.distanceTo(targetPos);
            if (!isWithinRange(targetDistance) || targetDistance == 0.0D) continue;

            BlockHitResult blockHit = level.clip(new ClipContext(
                    eyePos, targetPos, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
            boolean hitBlock = blockHit.getType() == HitResult.Type.BLOCK;
            double blockDistance = hitBlock ? eyePos.distanceTo(blockHit.getLocation()) : Double.POSITIVE_INFINITY;
            if (isStrictlyVisible(blockDistance, targetDistance, hitBlock)) visible.add(candidate);
        }

        visible.sort(Comparator.comparingDouble(item -> eyePos.distanceTo(
                item.position().add(0.0D, item.getBbHeight() * 0.5D, 0.0D))));
        return List.copyOf(visible);
    }

    public static ItemEntity findTarget(Level level, Player player, float partialTick) {
        List<ItemEntity> targets = findTargets(level, player, partialTick);
        return targets.isEmpty() ? null : targets.get(0);
    }

    static boolean isWithinRange(double distance) {
        return distance >= 0.0D && distance <= MAX_DISTANCE + 1.0E-7D;
    }

    static boolean isStrictlyVisible(double hitBlockDist, double hitItemDist, boolean blockHit) {
        return blockHit
                ? hitBlockDist > hitItemDist + 1.0E-5D
                : isWithinRange(hitItemDist);
    }
}
