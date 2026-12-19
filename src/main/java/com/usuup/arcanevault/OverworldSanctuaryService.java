package com.usuup.arcanevault;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.List;
import java.util.Optional;

public final class OverworldSanctuaryService {
    public static final int MINIMUM_DISTANCE_BLOCKS = 5_000;
    public static final int TEMPLATE_WIDTH = 98;
    public static final int TEMPLATE_HEIGHT = 135;
    public static final int TEMPLATE_FLOOR_LOCAL_Y = 120;
    private static final long MINIMUM_DISTANCE_SQUARED = (long) MINIMUM_DISTANCE_BLOCKS * MINIMUM_DISTANCE_BLOCKS;
    private static final Identifier TEMPLATE_ID = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "oathkeeper_arena");
    private static final int AUTO_PLACEMENT_INTERVAL_TICKS = 1_200;
    private static final int AUTO_PLACEMENT_OFFSET_MIN = 64;
    private static final int AUTO_PLACEMENT_OFFSET_MAX = 80;

    private OverworldSanctuaryService() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(OverworldSanctuaryService::tickServer);
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> registerCommands(dispatcher));
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("arcanevault")
                .then(Commands.literal("sanctuary")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("locate").executes(context -> locate(context.getSource())))
                        .then(Commands.literal("place")
                                .executes(context -> place(context.getSource(), context.getSource().getPosition().x,
                                        context.getSource().getPosition().z))
                                .then(Commands.argument("position", Vec3Argument.vec3())
                                        .executes(context -> {
                                            var position = Vec3Argument.getVec3(context, "position");
                                            return place(context.getSource(), position.x, position.z);
                                        })))));
    }

    private static int locate(CommandSourceStack source) {
        if (!source.getLevel().dimension().equals(Level.OVERWORLD)) {
            source.sendFailure(Component.literal("Sanctuary locations are stored in the Overworld."));
            return 0;
        }
        List<OverworldSanctuarySavedData.Location> locations =
                OverworldSanctuarySavedData.get(source.getServer()).getLocations();
        if (locations.isEmpty()) {
            source.sendFailure(Component.literal("No Overworld Void Arena Sanctuary has been generated yet."));
            return 0;
        }
        double sx = source.getPosition().x, sz = source.getPosition().z;
        OverworldSanctuarySavedData.Location nearest = locations.stream()
                .min(java.util.Comparator.comparingDouble(location -> {
                    double dx = location.x() - sx, dz = location.z() - sz;
                    return dx * dx + dz * dz;
                })).orElseThrow();
        source.sendSuccess(() -> Component.literal("Nearest Void Arena Sanctuary: "
                + nearest.x() + " " + nearest.y() + " " + nearest.z()
                + " (total recorded: " + locations.size() + ").").withStyle(ChatFormatting.AQUA), false);
        return 1;
    }

    private static int place(CommandSourceStack source, double x, double z) {
        ServerLevel level = source.getLevel();
        if (!level.dimension().equals(Level.OVERWORLD)) {
            source.sendFailure(Component.literal("Use /arcanevault sanctuary place in the Overworld."));
            return 0;
        }
        int blockX = net.minecraft.util.Mth.floor(x);
        int blockZ = net.minecraft.util.Mth.floor(z);
        int floorY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, blockX, blockZ) - 1;
        BlockPos center = new BlockPos(blockX, floorY, blockZ);
        if (!placeSanctuaryAt(level, center)) {
            source.sendFailure(Component.literal("Sanctuary placement rejected: the site must be 5,000+ blocks from world spawn and every recorded sanctuary, with the full template area loaded and inside the world border."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Placed Void Arena Sanctuary at "
                + center.getX() + " " + center.getY() + " " + center.getZ() + ".").withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static void tickServer(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (level.getGameTime() % AUTO_PLACEMENT_INTERVAL_TICKS != 0L) return;
        OverworldSanctuarySavedData data = OverworldSanctuarySavedData.get(server);
        BlockPos spawn = level.getRespawnData().pos();
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || horizontalDistanceSquared(player.blockPosition(), spawn) < MINIMUM_DISTANCE_SQUARED) continue;
            for (int attempt = 0; attempt < 12; attempt++) {
                double angle = level.getRandom().nextDouble() * Math.PI * 2.0D;
                int distance = AUTO_PLACEMENT_OFFSET_MIN
                        + level.getRandom().nextInt(AUTO_PLACEMENT_OFFSET_MAX - AUTO_PLACEMENT_OFFSET_MIN + 1);
                int x = player.blockPosition().getX() + (int) Math.round(Math.cos(angle) * distance);
                int z = player.blockPosition().getZ() + (int) Math.round(Math.sin(angle) * distance);
                int floorY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                if (placeSanctuaryAt(level, new BlockPos(x, floorY, z))) return;
            }
        }
    }

    public static boolean isLocationAllowed(BlockPos center, BlockPos worldSpawn,
                                            List<OverworldSanctuarySavedData.Location> existing) {
        if (center == null || worldSpawn == null || horizontalDistanceSquared(center, worldSpawn) < MINIMUM_DISTANCE_SQUARED)
            return false;
        if (existing == null) return true;
        for (OverworldSanctuarySavedData.Location location : existing) {
            if (horizontalDistanceSquared(center, new BlockPos(location.x(), location.y(), location.z()))
                    < MINIMUM_DISTANCE_SQUARED) return false;
        }
        return true;
    }

    private static long horizontalDistanceSquared(BlockPos a, BlockPos b) {
        long dx = (long) a.getX() - b.getX(), dz = (long) a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    private static boolean placeSanctuaryAt(ServerLevel level, BlockPos center) {
        if (level == null || center == null) return false;
        OverworldSanctuarySavedData data = OverworldSanctuarySavedData.get(level.getServer());
        if (!isLocationAllowed(center, level.getRespawnData().pos(), data.getLocations())) return false;

        BlockPos origin = new BlockPos(center.getX() - 49, center.getY() - TEMPLATE_FLOOR_LOCAL_Y,
                center.getZ() - 49);
        if (!isFootprintLoaded(level, origin) || !isInsideWorldBorder(level, origin)) return false;

        Optional<StructureTemplate> optional = level.getServer().getStructureTemplateManager().get(TEMPLATE_ID);
        if (optional.isEmpty()) {
            ArcaneVault.LOGGER.warn("Cannot place Overworld Sanctuary: missing structure template {}.", TEMPLATE_ID);
            return false;
        }
        StructureTemplate template = optional.get();
        var size = template.getSize();
        if (size.getX() != TEMPLATE_WIDTH || size.getY() != TEMPLATE_HEIGHT || size.getZ() != TEMPLATE_WIDTH) {
            ArcaneVault.LOGGER.warn("Cannot place Overworld Sanctuary: oathkeeper_arena template has unexpected size {}.", size);
            return false;
        }
        if (!template.placeInWorld(level, origin, origin, new StructurePlaceSettings(), level.getRandom(), 3)) return false;

        applyTemplatePostProcessing(level, origin, center);
        placeFortressWallLanterns(level, center);
        data.addLocation(center.getX(), center.getY(), center.getZ());
        return true;
    }

    private static boolean isFootprintLoaded(ServerLevel level, BlockPos origin) {
        int minChunkX = origin.getX() >> 4, maxChunkX = (origin.getX() + TEMPLATE_WIDTH - 1) >> 4;
        int minChunkZ = origin.getZ() >> 4, maxChunkZ = (origin.getZ() + TEMPLATE_WIDTH - 1) >> 4;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (!level.hasChunkAt(new BlockPos((chunkX << 4) + 8,
                        origin.getY() + TEMPLATE_FLOOR_LOCAL_Y, (chunkZ << 4) + 8))) return false;
            }
        }
        return true;
    }

    private static boolean isInsideWorldBorder(ServerLevel level, BlockPos origin) {
        return level.getWorldBorder().isWithinBounds(origin)
                && level.getWorldBorder().isWithinBounds(origin.offset(TEMPLATE_WIDTH - 1, 0, TEMPLATE_WIDTH - 1));
    }

    private static void applyTemplatePostProcessing(ServerLevel level, BlockPos origin, BlockPos center) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = origin.getX(); x < origin.getX() + TEMPLATE_WIDTH; x++) {
            for (int y = origin.getY(); y < origin.getY() + TEMPLATE_HEIGHT; y++) {
                for (int z = origin.getZ(); z < origin.getZ() + TEMPLATE_WIDTH; z++) {
                    cursor.set(x, y, z);
                    if (level.getBlockState(cursor).is(Blocks.LANTERN))
                        level.setBlock(cursor, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }

        var redstoneBlock = Blocks.REDSTONE_BLOCK.defaultBlockState();
        var litLamp = Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true);
        var floorGlass = Blocks.STAINED_GLASS.black().defaultBlockState();
        for (int localX = 0; localX < TEMPLATE_WIDTH; localX += 7) {
            for (int localZ = 0; localZ < TEMPLATE_WIDTH; localZ += 7) {
                int x = origin.getX() + localX, z = origin.getZ() + localZ;
                long dx = (long) x - center.getX(), dz = (long) z - center.getZ();
                if (dx * dx + dz * dz <= 36L) continue;
                BlockPos floorPos = new BlockPos(x, center.getY(), z);
                if (!level.getBlockState(floorPos).isSolidRender() || !level.getBlockState(floorPos.above()).isAir()) continue;
                level.setBlock(floorPos.below(2), redstoneBlock, 3);
                level.setBlock(floorPos.below(), litLamp, 3);
                level.setBlock(floorPos, floorGlass, 3);
            }
        }
    }

    private static void placeFortressWallLanterns(ServerLevel level, BlockPos center) {
        var lantern = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false);
        for (int coordinate = -48; coordinate <= 48; coordinate += 4) {
            placeWallLantern(level, center.getX() - 48, center.getZ() + coordinate, center.getY(), lantern);
            placeWallLantern(level, center.getX() + 48, center.getZ() + coordinate, center.getY(), lantern);
            placeWallLantern(level, center.getX() + coordinate, center.getZ() - 48, center.getY(), lantern);
            placeWallLantern(level, center.getX() + coordinate, center.getZ() + 48, center.getY(), lantern);
        }
    }

    private static void placeWallLantern(ServerLevel level, int x, int z, int centerY,
                                         net.minecraft.world.level.block.state.BlockState lantern) {
        for (int y = centerY + 26; y >= centerY - 4; y--) {
            if (!level.getBlockState(new BlockPos(x, y, z)).isSolidRender()) continue;
            BlockPos position = new BlockPos(x, y + 1, z);
            if (level.getBlockState(position).isAir()) level.setBlock(position, lantern, 3);
            return;
        }
    }

    static boolean isLocationAllowedForGameTest(BlockPos center, BlockPos spawn,
                                                List<OverworldSanctuarySavedData.Location> existing) {
        return isLocationAllowed(center, spawn, existing);
    }

    static void applyTemplatePostProcessingForGameTest(ServerLevel level, BlockPos origin, BlockPos center) {
        applyTemplatePostProcessing(level, origin, center);
    }

    static boolean placeSanctuaryAtForGameTest(ServerLevel level, BlockPos center) {
        return placeSanctuaryAt(level, center);
    }
}
