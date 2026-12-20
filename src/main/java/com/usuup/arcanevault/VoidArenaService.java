package com.usuup.arcanevault;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.Optional;
import java.util.Set;

/**
 * Creates the Stage 3 arena once per Void Arena dimension and exposes
 * temporary operator-only visit/leave commands for administrative review.
 */
public final class VoidArenaService {
    private static final int CENTER_X = 0;
    private static final int FLOOR_Y = 64;
    private static final int CENTER_Z = 0;
    private static final int ARENA_RADIUS = 28;
    private static final int ARENA_RADIUS_SQUARED = ARENA_RADIUS * ARENA_RADIUS;
    private static final Identifier TEMPLATE_ID = Identifier.fromNamespaceAndPath(
            ArcaneVault.MOD_ID, "oathkeeper_arena");

    private VoidArenaService() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                registerCommands(dispatcher));
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) ->
                !isProtectedDimension(world.dimension()) || isCreativeModificationAllowed(player));
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!world.dimension().equals(VoidArenaDimensions.VOID_ARENA)
                    || isCreativeModificationAllowed(player)) return net.minecraft.world.InteractionResult.PASS;
            return isBlockOrFluidPlacement(player.getItemInHand(hand))
                    ? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS;
        });
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (!world.dimension().equals(VoidArenaDimensions.VOID_ARENA)
                    || isCreativeModificationAllowed(player)) return net.minecraft.world.InteractionResult.PASS;
            return isBlockOrFluidPlacement(player.getItemInHand(hand))
                    ? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS;
        });
    }

    static boolean isProtectedDimension(ResourceKey<Level> dimension) {
        return VoidArenaDimensions.VOID_ARENA.equals(dimension);
    }

    static boolean isCreativeModificationAllowed(Player player) {
        return player != null && isCreativeModificationAllowed(player.isCreative());
    }

    static boolean isCreativeModificationAllowed(boolean creative) {
        return creative;
    }

    static boolean isBlockOrFluidPlacement(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && (stack.getItem() instanceof BlockItem || stack.getItem() instanceof BucketItem);
    }

    static BlockPos arenaTemplateOrigin() {
        return new BlockPos(-49, -56, -49);
    }

    public static boolean ensureArenaGenerated(ServerLevel level) {
        if (level == null || !level.dimension().equals(VoidArenaDimensions.VOID_ARENA)) {
            return false;
        }
        return ensureArenaGeneratedInternal(level);
    }

    // GameTestServer intentionally runs only its synthetic test dimension.
    // This package-private entry exercises the exact same generator and
    // dimension-local SavedData logic without pretending that test world is
    // the production Void Arena dimension.
    static boolean ensureArenaGeneratedForGameTest(ServerLevel level) {
        return ensureArenaGeneratedInternal(level);
    }

    private static boolean ensureArenaGeneratedInternal(ServerLevel level) {
        if (level == null) return false;
        VoidArenaSavedData savedData = VoidArenaSavedData.get(level);
        if (savedData.isArenaGenerated()) {
            if (!savedData.areFortressLanternsPlaced()) {
                placeFortressWallLanterns(level);
                savedData.markFortressLanternsPlaced();
            }
            return false;
        }

        if (!tryPlaceTemplate(level)) {
            buildCircularSanctum(level);
            ArcaneVault.LOGGER.info("Built the fallback Circular Sanctum in arcanevault:void_arena.");
        } else {
            applyTemplatePostProcessing(level);
            ArcaneVault.LOGGER.info("Placed data/arcanevault/structure/oathkeeper_arena.nbt in arcanevault:void_arena.");
        }

        placeFortressWallLanterns(level);
        savedData.markFortressLanternsPlaced();
        savedData.markArenaGenerated();
        return true;
    }

    private static boolean tryPlaceTemplate(ServerLevel level) {
        StructureTemplateManager manager = level.getServer().getStructureTemplateManager();
        Optional<StructureTemplate> optional = manager.get(TEMPLATE_ID);
        if (optional.isEmpty()) return false;

        StructureTemplate template = optional.get();
        var size = template.getSize();
        // Authored 98x135x98 template: local courtyard Y=120 maps to world Y=64.
        if (size.getX() != 98 || size.getY() != 135 || size.getZ() != 98) {
            ArcaneVault.LOGGER.warn("Ignoring oathkeeper_arena template with unexpected size {}.", size);
            return false;
        }
        BlockPos origin = arenaTemplateOrigin();

        // The template is centered on the arena origin. No rotation or mirror
        // is applied, so a symmetric source template stays symmetric.
        return template.placeInWorld(
                level,
                origin,
                origin,
                new StructurePlaceSettings(),
                level.getRandom(),
                3
        );
    }

    static void applyTemplatePostProcessingForGameTest(ServerLevel level) {
        applyTemplatePostProcessing(level);
    }

    static BlockPos firstTemplateBlockPositionForGameTest(ServerLevel level,
                                                           net.minecraft.world.level.block.Block block) {
        if (level == null || block == null) return null;
        return level.getServer().getStructureTemplateManager().get(TEMPLATE_ID)
                .flatMap(template -> template.filterBlocks(
                        BlockPos.ZERO, new StructurePlaceSettings(), block, false).stream().findFirst())
                .map(info -> arenaTemplateOrigin().offset(info.pos()))
                .orElse(null);
    }

    /**
     * Applies the authored-arena cleanup and flush floor-light grid after the
     * structure template has been placed. Coordinates are bounded to the exact
     * 98 x 135 x 98 template footprint; soul lanterns are intentionally kept.
     */
    private static void applyTemplatePostProcessing(ServerLevel level) {
        BlockPos origin = arenaTemplateOrigin();
        Optional<StructureTemplate> template = level.getServer().getStructureTemplateManager().get(TEMPLATE_ID);
        if (template.isPresent()) {
            for (StructureTemplate.StructureBlockInfo lantern : template.get().filterBlocks(
                    BlockPos.ZERO, new StructurePlaceSettings(), Blocks.LANTERN, false)) {
                BlockPos position = origin.offset(lantern.pos());
                if (level.getBlockState(position).is(Blocks.LANTERN)) {
                    level.setBlock(position, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }

        var redstoneBlock = Blocks.REDSTONE_BLOCK.defaultBlockState();
        var litLamp = Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true);
        var floorGlass = Blocks.STAINED_GLASS.black().defaultBlockState();
        for (int x = origin.getX(); x < origin.getX() + 98; x += 7) {
            for (int z = origin.getZ(); z < origin.getZ() + 98; z += 7) {
                if (x * x + z * z <= 36) continue;

                BlockPos floorPos = new BlockPos(x, FLOOR_Y, z);
                if (!level.getBlockState(floorPos).isSolidRender()
                        || !level.getBlockState(floorPos.above()).isAir()) {
                    continue;
                }

                level.setBlock(new BlockPos(x, FLOOR_Y - 2, z), redstoneBlock, 3);
                level.setBlock(new BlockPos(x, FLOOR_Y - 1, z), litLamp, 3);
                level.setBlock(floorPos, floorGlass, 3);
            }
        }
    }


    static void placeFortressWallLanterns(ServerLevel level) {
        placeFortressWallLanterns(level, 0, 0);
    }

    private static void placeFortressWallLanterns(ServerLevel level, int originX, int originZ) {
        if (level == null) return;
        var lantern = Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false);
        for (int coordinate = -48; coordinate <= 48; coordinate += 4) {
            placeWallLantern(level, originX - 48, originZ + coordinate, lantern);
            placeWallLantern(level, originX + 48, originZ + coordinate, lantern);
            placeWallLantern(level, originX + coordinate, originZ - 48, lantern);
            placeWallLantern(level, originX + coordinate, originZ + 48, lantern);
        }
    }

    private static void placeWallLantern(ServerLevel level, int x, int z,
                                         net.minecraft.world.level.block.state.BlockState lantern) {
        int surfaceY = findWallSurfaceY(level, x, z);
        if (surfaceY < 0) return;
        BlockPos position = new BlockPos(x, surfaceY + 1, z);
        if (level.getBlockState(new BlockPos(x, surfaceY, z)).isSolidRender()
                && level.getBlockState(position).isAir()) {
            level.setBlock(position, lantern, 3);
        }
    }

    static int findWallSurfaceYForGameTest(ServerLevel level, int x, int z) {
        return findWallSurfaceY(level, x, z);
    }

    static int findWallSurfaceYForGameTest(ServerLevel level, BlockPos origin, int x, int z) {
        return findWallSurfaceY(level, origin.getX() + x, origin.getZ() + z);
    }

    private static int findWallSurfaceY(ServerLevel level, int x, int z) {
        for (int y = 90; y >= 60; y--) {
            if (level.getBlockState(new BlockPos(x, y, z)).isSolidRender()) return y;
        }
        return -1;
    }

    static void placeFortressWallLanternsForGameTest(ServerLevel level) {
        placeFortressWallLanterns(level);
    }

    static void placeFortressWallLanternsForGameTest(ServerLevel level, BlockPos origin) {
        placeFortressWallLanterns(level, origin.getX(), origin.getZ());
    }

    private static void buildCircularSanctum(ServerLevel level) {
        buildFloor(level);
        buildPillars(level);
        buildOuterWall(level);
        buildHiddenLighting(level);
    }

    private static void buildFloor(ServerLevel level) {
        for (int x = -ARENA_RADIUS; x <= ARENA_RADIUS; x++) {
            for (int z = -ARENA_RADIUS; z <= ARENA_RADIUS; z++) {
                int distanceSquared = x * x + z * z;
                if (distanceSquared > ARENA_RADIUS_SQUARED) continue;

                var floor = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
                if (distanceSquared <= 16) {
                    floor = distanceSquared <= 4
                            ? Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState()
                            : Blocks.CRYING_OBSIDIAN.defaultBlockState();
                } else if (distanceSquared >= 14 * 14 && distanceSquared <= 18 * 18) {
                    floor = Blocks.DEEPSLATE_TILES.defaultBlockState();
                }

                level.setBlock(new BlockPos(x, FLOOR_Y, z), floor, 3);
            }
        }
    }

    private static void buildHiddenLighting(ServerLevel level) {
        int[][] lights = {
                {22, 0}, {16, 16}, {0, 22}, {-16, 16},
                {-22, 0}, {-16, -16}, {0, -22}, {16, -16}
        };
        for (int[] light : lights) {
            level.setBlock(new BlockPos(light[0], FLOOR_Y - 1, light[1]),
                    Blocks.SEA_LANTERN.defaultBlockState(), 3);
            level.setBlock(new BlockPos(light[0], FLOOR_Y, light[1]),
                    Blocks.STAINED_GLASS.black().defaultBlockState(), 3);
        }
    }

    private static void buildPillars(ServerLevel level) {
        int[][] pillars = {
                {16, 0}, {11, 11}, {0, 16}, {-11, 11},
                {-16, 0}, {-11, -11}, {0, -16}, {11, -11}
        };

        var pillarState = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        var lanternState = Blocks.SOUL_LANTERN.defaultBlockState()
                .setValue(LanternBlock.HANGING, true);

        for (int[] pillar : pillars) {
            int minX = pillar[0] - 1;
            int minZ = pillar[1] - 1;
            for (int dx = 0; dx < 2; dx++) {
                for (int dz = 0; dz < 2; dz++) {
                    for (int y = FLOOR_Y + 1; y <= FLOOR_Y + 7; y++) {
                        level.setBlock(new BlockPos(minX + dx, y, minZ + dz), pillarState, 3);
                    }
                }
            }
            level.setBlock(new BlockPos(pillar[0], FLOOR_Y + 8, pillar[1]), lanternState, 3);
            level.setBlock(new BlockPos(pillar[0], FLOOR_Y + 9, pillar[1]), pillarState, 3);
        }
    }

    private static void buildOuterWall(ServerLevel level) {
        var wallState = Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState();
        for (int x = -ARENA_RADIUS; x <= ARENA_RADIUS; x++) {
            for (int z = -ARENA_RADIUS; z <= ARENA_RADIUS; z++) {
                int distanceSquared = x * x + z * z;
                if (distanceSquared < 27 * 27 || distanceSquared > ARENA_RADIUS_SQUARED) continue;
                for (int y = FLOOR_Y + 1; y <= FLOOR_Y + 3; y++) {
                    level.setBlock(new BlockPos(x, y, z), wallState, 3);
                }
            }
        }

        // Approximately eight blocks of arc length between obsidian supports.
        int supportCount = 22;
        for (int i = 0; i < supportCount; i++) {
            double angle = (Math.PI * 2.0D * i) / supportCount;
            int x = (int) Math.round(Math.cos(angle) * ARENA_RADIUS);
            int z = (int) Math.round(Math.sin(angle) * ARENA_RADIUS);
            for (int y = FLOOR_Y + 1; y <= FLOOR_Y + 4; y++) {
                level.setBlock(new BlockPos(x, y, z), Blocks.OBSIDIAN.defaultBlockState(), 3);
            }
        }
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("arcanevault")
                .then(Commands.literal("arena")
                        .then(Commands.literal("visit").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .executes(context -> visitArena(context.getSource())))
                        .then(Commands.literal("leave").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .executes(context -> leaveArena(context.getSource())))));
    }

    private static int visitArena(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (player.level().dimension().equals(VoidArenaDimensions.VOID_ARENA)) {
            source.sendFailure(Component.literal("You are already in the Void Arena."));
            return 0;
        }

        ServerLevel arena = source.getServer().getLevel(VoidArenaDimensions.VOID_ARENA);
        if (arena == null) {
            source.sendFailure(Component.literal("The Void Arena dimension is not available in this world."));
            return 0;
        }

        ensureArenaGenerated(arena);
        VoidArenaSavedData savedData = VoidArenaSavedData.get(arena);
        if (!savedData.hasReturnLocation(player.getUUID())) {
            savedData.putReturnLocation(player.getUUID(), new VoidArenaSavedData.ReturnLocation(
                    player.level().dimension().identifier().toString(),
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    player.getYRot(),
                    player.getXRot()
            ));
        }

        boolean teleported = player.teleportTo(
                arena, OathkeeperStage3Service.duelPlayerSpawn().x,
                OathkeeperStage3Service.duelPlayerSpawnForGameTest().y,
                OathkeeperStage3Service.duelPlayerSpawnForGameTest().z, Set.of(), -45.0F, 0.0F, true);
        if (!teleported) {
            source.sendFailure(Component.literal("Could not teleport you to the Void Arena."));
            return 0;
        }

        source.sendSuccess(() -> Component.literal("Entered the Void Arena. Use /arcanevault arena leave to return."), false);
        return 1;
    }

    private static int leaveArena(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!player.level().dimension().equals(VoidArenaDimensions.VOID_ARENA)) {
            source.sendFailure(Component.literal("You must be in the Void Arena to use this command."));
            return 0;
        }

        ServerLevel arena = source.getServer().getLevel(VoidArenaDimensions.VOID_ARENA);
        if (arena == null) {
            source.sendFailure(Component.literal("The Void Arena dimension is not available."));
            return 0;
        }

        VoidArenaSavedData savedData = VoidArenaSavedData.get(arena);
        VoidArenaSavedData.ReturnLocation destination = savedData.getReturnLocation(player.getUUID());
        if (destination == null) {
            source.sendFailure(Component.literal("No saved return location was found for you."));
            return 0;
        }

        final ResourceKey<Level> destinationKey;
        try {
            destinationKey = ResourceKey.create(Registries.DIMENSION, Identifier.parse(destination.dimension()));
        } catch (IllegalArgumentException exception) {
            source.sendFailure(Component.literal("The saved return dimension is invalid."));
            return 0;
        }

        ServerLevel destinationLevel = source.getServer().getLevel(destinationKey);
        if (destinationLevel == null) {
            source.sendFailure(Component.literal("Your saved return dimension is not available."));
            return 0;
        }

        boolean teleported = player.teleportTo(
                destinationLevel,
                destination.x(),
                destination.y(),
                destination.z(),
                Set.of(),
                destination.yaw(),
                destination.pitch(),
                true
        );
        if (!teleported) {
            source.sendFailure(Component.literal("Could not return you to your saved location."));
            return 0;
        }

        savedData.removeReturnLocation(player.getUUID());
        source.sendSuccess(() -> Component.literal("Returned to your saved location."), false);
        return 1;
    }
}
