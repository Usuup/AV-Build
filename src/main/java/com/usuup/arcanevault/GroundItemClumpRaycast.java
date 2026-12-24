package com.usuup.arcanevault;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/** Strict six-block ray test for the nearest visible clumped ItemEntity. */
public final class GroundItemClumpRaycast {
    public static final double MAX_DISTANCE = 6.0D;
    private static final double ENTITY_INFLATION = 0.25D;

    private GroundItemClumpRaycast() {}

    public static ItemEntity findTarget(Level level, Player player, float partialTick) {
        if (level == null || player == null || player.isRemoved()) return null;
        Vec3 eyePos = player.getEyePosition(partialTick);
        Vec3 view = player.getViewVector(partialTick).normalize();
        Vec3 endPos = eyePos.add(view.scale(MAX_DISTANCE));

        BlockHitResult blockHit = level.clip(new ClipContext(
                eyePos, endPos, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        boolean hitBlock = blockHit.getType() == HitResult.Type.BLOCK;
        double maxDist = hitBlock ? eyePos.distanceTo(blockHit.getLocation()) : MAX_DISTANCE;
        if (maxDist <= 0.0D) return null;

        Vec3 clippedEnd = eyePos.add(view.scale(maxDist));
        AABB searchBounds = new AABB(eyePos, endPos).inflate(ENTITY_INFLATION);
        ItemEntity nearest = null;
        double nearestDistance = Double.POSITIVE_INFINITY;

        for (ItemEntity candidate : level.getEntitiesOfClass(ItemEntity.class, searchBounds,
                entity -> !entity.isRemoved() && !entity.getItem().isEmpty())) {
            int maxStack = candidate.getItem().getMaxStackSize();
            if (maxStack <= 1 || GroundItemClumpService.totalCount(candidate) <= maxStack) continue;
            Optional<Vec3> intersection = candidate.getBoundingBox()
                    .inflate(ENTITY_INFLATION).clip(eyePos, clippedEnd);
            if (intersection.isEmpty()) continue;
            double hitItemDist = eyePos.distanceTo(intersection.get());
            if (isStrictlyVisible(maxDist, hitItemDist, hitBlock) && hitItemDist < nearestDistance) {
                nearest = candidate;
                nearestDistance = hitItemDist;
            }
        }
        return nearest;
    }

    static boolean isStrictlyVisible(double hitBlockDist, double hitItemDist, boolean blockHit) {
        return blockHit ? hitBlockDist > hitItemDist : hitItemDist <= MAX_DISTANCE + 1.0E-7D;
    }
}
