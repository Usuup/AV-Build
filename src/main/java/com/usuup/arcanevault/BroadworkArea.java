package com.usuup.arcanevault;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import java.util.ArrayList;
import java.util.List;

/** Shared deterministic 9x9 geometry for Broadwork armor-enchantment actions and previews. */
public final class BroadworkArea {
    public enum FacingQuadrant { NORTH, EAST, SOUTH, WEST }
    private BroadworkArea() {}

    /** Minecraft yaw: 0° faces South, 90° West, 180° North, and 270° East. */
    public static FacingQuadrant quadrant(float yaw) {
        float normalized = yaw % 360.0F;
        if (normalized < 0.0F) normalized += 360.0F;
        if (normalized < 45.0F || normalized >= 315.0F) return FacingQuadrant.SOUTH;
        if (normalized < 135.0F) return FacingQuadrant.WEST;
        if (normalized < 225.0F) return FacingQuadrant.NORTH;
        return FacingQuadrant.EAST;
    }

    public static List<BlockPos> collect(BlockPos center, float yaw, float pitch) {
        return collect(center, yaw, pitch, BroadworkOrientationMode.AUTO, Direction.NORTH);
    }

    /** AUTO uses absolute pitch and the actual hit face; overrides ignore camera pitch. */
    public static boolean isHorizontal(float yaw, float pitch, BroadworkOrientationMode mode, Direction hitFace) {
        BroadworkOrientationMode selected = mode == null ? BroadworkOrientationMode.AUTO : mode;
        return switch (selected) {
            case HORIZONTAL -> true;
            case VERTICAL -> false;
            case AUTO -> Math.abs(pitch) >= 45.0F || hitFace == Direction.UP || hitFace == Direction.DOWN;
        };
    }

    public static List<BlockPos> collect(BlockPos center, float yaw, float pitch,
                                         BroadworkOrientationMode mode, Direction hitFace) {
        ArrayList<BlockPos> positions = new ArrayList<>(81);
        positions.add(center.immutable());
        FacingQuadrant facing = quadrant(yaw);
        boolean horizontal = isHorizontal(yaw, pitch, mode, hitFace);
        for (int first = -4; first <= 4; first++) {
            for (int second = -4; second <= 4; second++) {
                if (first == 0 && second == 0) continue;
                BlockPos offset = horizontal ? center.offset(first, 0, second)
                        : switch (facing) {
                            case NORTH, SOUTH -> center.offset(first, second, 0);
                            case EAST, WEST -> center.offset(0, second, first);
                        };
                positions.add(offset.immutable());
            }
        }
        return List.copyOf(positions);
    }
}
