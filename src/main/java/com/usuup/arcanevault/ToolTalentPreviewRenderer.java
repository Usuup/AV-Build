package com.usuup.arcanevault;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;

public final class ToolTalentPreviewRenderer {
    private record Edge(long first, long second) {
        static Edge of(BlockPos a, BlockPos b) {
            long first = a.asLong();
            long second = b.asLong();
            return Long.compareUnsigned(first, second) <= 0
                    ? new Edge(first, second) : new Edge(second, first);
        }
    }

    private ToolTalentPreviewRenderer() {}

    public static void register() {
        LevelRenderEvents.BEFORE_GIZMOS.register(context -> {
            var preview = ToolTalentPreviewClientState.positions();
            if (preview.isEmpty()) return;
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null || minecraft.player == null) {
                ToolTalentPreviewClientState.clear();
                return;
            }

            if (ToolTalentPreviewClientState.mode() == ToolTalentPreviewPayload.MODE_BROADWORK) {
                BlockPos origin = preview.get(0);
                preview = preview.stream()
                        .filter(pos -> BroadworkVisibility.isVisible(minecraft.level, minecraft.player, origin, pos))
                        .toList();
                if (preview.isEmpty()) return;
            }

            int color = switch (ToolTalentPreviewClientState.mode()) {
                case ToolTalentPreviewPayload.MODE_TIMBER,
                     ToolTalentPreviewPayload.MODE_VEINMINER,
                     ToolTalentPreviewPayload.MODE_HARVESTER,
                     ToolTalentPreviewPayload.MODE_SMS,
                     ToolTalentPreviewPayload.MODE_BROADWORK -> 0xFFFFFFFF;
                default -> 0;
            };
            if (color == 0) return;

            LongOpenHashSet occupied = new LongOpenHashSet();
            for (BlockPos pos : preview) {
                if (minecraft.level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null) {
                    occupied.add(pos.asLong());
                }
            }
            if (occupied.isEmpty()) return;

            // Build the actual boundary of the voxel union. Coplanar seams between adjacent
            // blocks have only one face normal and are omitted; true outside/crease edges remain.
            Map<Edge, EnumSet<Direction>> boundary = new HashMap<>();
            for (long packed : occupied) {
                BlockPos pos = BlockPos.of(packed);
                int x = pos.getX(), y = pos.getY(), z = pos.getZ();
                for (Direction face : Direction.values()) {
                    if (!occupied.contains(pos.relative(face).asLong())) {
                        addFaceEdges(boundary, x, y, z, face);
                    }
                }
            }

            try (var collection = context.levelRenderer().collectPerFrameRenderThreadGizmos()) {
                for (Map.Entry<Edge, EnumSet<Direction>> entry : boundary.entrySet()) {
                    if (entry.getValue().size() < 2) continue;
                    BlockPos a = BlockPos.of(entry.getKey().first());
                    BlockPos b = BlockPos.of(entry.getKey().second());
                    Gizmos.line(Vec3.atLowerCornerOf(a), Vec3.atLowerCornerOf(b), color, 2.0F);
                }
            }
        });
    }

    private static void addFaceEdges(Map<Edge, EnumSet<Direction>> edges,
                                     int x, int y, int z, Direction face) {
        BlockPos a, b, c, d;
        switch (face) {
            case DOWN -> {
                a = new BlockPos(x, y, z); b = new BlockPos(x + 1, y, z);
                c = new BlockPos(x + 1, y, z + 1); d = new BlockPos(x, y, z + 1);
            }
            case UP -> {
                a = new BlockPos(x, y + 1, z); b = new BlockPos(x + 1, y + 1, z);
                c = new BlockPos(x + 1, y + 1, z + 1); d = new BlockPos(x, y + 1, z + 1);
            }
            case NORTH -> {
                a = new BlockPos(x, y, z); b = new BlockPos(x + 1, y, z);
                c = new BlockPos(x + 1, y + 1, z); d = new BlockPos(x, y + 1, z);
            }
            case SOUTH -> {
                a = new BlockPos(x, y, z + 1); b = new BlockPos(x + 1, y, z + 1);
                c = new BlockPos(x + 1, y + 1, z + 1); d = new BlockPos(x, y + 1, z + 1);
            }
            case WEST -> {
                a = new BlockPos(x, y, z); b = new BlockPos(x, y, z + 1);
                c = new BlockPos(x, y + 1, z + 1); d = new BlockPos(x, y + 1, z);
            }
            case EAST -> {
                a = new BlockPos(x + 1, y, z); b = new BlockPos(x + 1, y, z + 1);
                c = new BlockPos(x + 1, y + 1, z + 1); d = new BlockPos(x + 1, y + 1, z);
            }
            default -> throw new IllegalStateException("Unexpected face: " + face);
        }
        addEdge(edges, a, b, face);
        addEdge(edges, b, c, face);
        addEdge(edges, c, d, face);
        addEdge(edges, d, a, face);
    }

    private static void addEdge(Map<Edge, EnumSet<Direction>> edges,
                                BlockPos a, BlockPos b, Direction face) {
        edges.computeIfAbsent(Edge.of(a, b), ignored -> EnumSet.noneOf(Direction.class)).add(face);
    }
}
