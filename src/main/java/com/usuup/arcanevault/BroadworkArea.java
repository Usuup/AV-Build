package com.usuup.arcanevault;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

/** Shared deterministic 3x3 geometry for Broadwork actions and Talent previews. */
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

    /**
     * Returns the center first, followed by the other eight positions.
     * Pitch >= 45° selects the horizontal X-Z plane. Otherwise the plane is
     * vertical and perpendicular to the player's yaw quadrant.
     */
    public static List<BlockPos> collect(BlockPos center, float yaw, float pitch) {
        ArrayList<BlockPos> positions = new ArrayList<>(9);
        positions.add(center.immutable());
        FacingQuadrant facing = quadrant(yaw);
        boolean horizontal = pitch >= 45.0F;

        for (int first = -1; first <= 1; first++) {
            for (int second = -1; second <= 1; second++) {
                if (first == 0 && second == 0) continue;
                BlockPos offset;
                if (horizontal) {
                    offset = center.offset(first, 0, second);
                } else {
                    offset = switch (facing) {
                        case NORTH, SOUTH -> center.offset(first, second, 0);
                        case EAST, WEST -> center.offset(0, second, first);
                    };
                }
                positions.add(offset.immutable());
            }
        }
        return List.copyOf(positions);
    }
}
