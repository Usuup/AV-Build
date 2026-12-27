package com.usuup.arcanevault;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.Set;

/** Operator access to the procedural Dungeon dimension. */
public final class DungeonService {
    private static final int SPAWN_X = 0;
    private static final int SPAWN_Y = 64;
    private static final int SPAWN_Z = 0;
    private static final int PLATFORM_RADIUS = 2;
    private static final int SPAWN_SEARCH_RADIUS = 4;

    private DungeonService() { }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                registerCommands(dispatcher));
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("arcanevault")
                .then(Commands.literal("dungeon")
                        .then(Commands.literal("visit")
                                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .executes(context -> visitDungeon(context.getSource())))
                        .then(Commands.literal("leave")
                                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .executes(context -> leaveDungeon(context.getSource())))));
    }

    public static void onRespawn(ServerPlayer oldPlayer, ServerPlayer newPlayer) {
        if (oldPlayer != null && oldPlayer.level().dimension().equals(DungeonDimensions.DUNGEON)
                && oldPlayer.level() instanceof ServerLevel dungeon) {
            DungeonSavedData.get(dungeon).removeReturnLocation(oldPlayer.getUUID());
            DungeonProgressionService.endExploration(oldPlayer);
        }
    }

    private static int visitDungeon(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (player.level().dimension().equals(DungeonDimensions.DUNGEON)) {
            source.sendFailure(Component.literal("You are already in the UnboundDungeon."));
            return 0;
        }
        ServerLevel dungeon = source.getServer().getLevel(DungeonDimensions.DUNGEON);
        if (dungeon == null) {
            source.sendFailure(Component.literal("The UnboundDungeon dimension is not available in this world."));
            return 0;
        }

        BlockPos spawn = ensureArrivalPlatform(dungeon);
        if (spawn == null) {
            source.sendFailure(Component.literal("No safe arrival position is available in the Dungeon."));
            return 0;
        }

        DungeonSavedData savedData = DungeonSavedData.get(dungeon);
        if (!savedData.hasReturnLocation(player.getUUID())) {
            savedData.putReturnLocation(player.getUUID(), new DungeonSavedData.ReturnLocation(
                    player.level().dimension().identifier().toString(), player.getX(), player.getY(), player.getZ(),
                    player.getYRot(), player.getXRot()));
        }

        boolean teleported = player.teleportTo(dungeon, spawn.getX() + 0.5D, spawn.getY(),
                spawn.getZ() + 0.5D, Set.of(), player.getYRot(), player.getXRot(), true);
        if (!teleported) {
            savedData.removeReturnLocation(player.getUUID());
            source.sendFailure(Component.literal("Could not teleport you to the Dungeon."));
            return 0;
        }
        DungeonProgressionService.beginExploration(dungeon, player);
        DungeonGenerationQueue.enqueueSpawnGroup(dungeon);
        source.sendSuccess(() -> Component.literal(
                "Entered the UnboundDungeon. Nearby rooms are generating progressively."), false);
        return 1;
    }

    private static int leaveDungeon(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!player.level().dimension().equals(DungeonDimensions.DUNGEON)) {
            source.sendFailure(Component.literal("You must be in the UnboundDungeon to use this command."));
            return 0;
        }
        ServerLevel dungeon = source.getServer().getLevel(DungeonDimensions.DUNGEON);
        if (dungeon == null) {
            source.sendFailure(Component.literal("The UnboundDungeon dimension is not available."));
            return 0;
        }
        DungeonSavedData savedData = DungeonSavedData.get(dungeon);
        DungeonSavedData.ReturnLocation destination = savedData.getReturnLocation(player.getUUID());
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
        long dungeonPlayers = source.getServer().getPlayerList().getPlayers().stream()
                .filter(candidate -> candidate.isAlive() && candidate.level().dimension().equals(DungeonDimensions.DUNGEON))
                .count();
        if (dungeonPlayers <= 1L) {
            if (!DungeonResetService.beginLastPlayerExit(dungeon, player, destination)) {
                source.sendFailure(Component.literal("Could not start the Dungeon reset safely."));
                return 0;
            }
            source.sendSuccess(() -> Component.literal("UnboundDungeon reset started. You will return automatically when it finishes."), false);
            return 1;
        }
        boolean teleported = player.teleportTo(destinationLevel, destination.x(), destination.y(), destination.z(),
                Set.of(), destination.yaw(), destination.pitch(), true);
        if (!teleported) {
            source.sendFailure(Component.literal("Could not return you to your saved location."));
            return 0;
        }
        savedData.removeReturnLocation(player.getUUID());
        DungeonProgressionService.endExploration(player);
        source.sendSuccess(() -> Component.literal("Returned to your saved location."), false);
        return 1;
    }

    /** Creates only the small immediate arrival platform; the room group is queued separately. */
    private static BlockPos ensureArrivalPlatform(ServerLevel level) {
        BlockPos spawnFeet = new BlockPos(SPAWN_X, SPAWN_Y, SPAWN_Z);
        DungeonGenerator.ensureStaticSpawnRoom(level);
        if (!level.getBlockState(spawnFeet.below()).isSolidRender()) {
            createArrivalPlatform(level, spawnFeet);
        }
        BlockPos safe = findSafeSpawn(level, spawnFeet);
        if (safe != null) DungeonGenerationQueue.enqueueSpawnGroup(level);
        return safe;
    }

    private static void createArrivalPlatform(ServerLevel level, BlockPos spawnFeet) {
        BlockPos centerFloor = spawnFeet.below();
        if (level.getBlockState(centerFloor).isSolidRender()) return;
        for (int dx = -PLATFORM_RADIUS; dx <= PLATFORM_RADIUS; dx++) {
            for (int dz = -PLATFORM_RADIUS; dz <= PLATFORM_RADIUS; dz++) {
                BlockPos floor = centerFloor.offset(dx, 0, dz);
                level.setBlock(floor, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), 3);
            }
        }
    }

    private static BlockPos findSafeSpawn(ServerLevel level, BlockPos preferredFeet) {
        for (int radius = 0; radius <= SPAWN_SEARCH_RADIUS; radius++) {
            for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                BlockPos feet = preferredFeet.offset(dx, 0, dz);
                if (level.getBlockState(feet.below()).isSolidRender()
                        && level.getBlockState(feet).isAir()
                        && level.getBlockState(feet.above()).isAir()) return feet;
            }
        }
        return null;
    }

    static void createArrivalPlatformForGameTest(ServerLevel level, BlockPos spawnFeet) {
        createArrivalPlatform(level, spawnFeet);
    }
    static BlockPos findSafeSpawnForGameTest(ServerLevel level, BlockPos preferredFeet) {
        return findSafeSpawn(level, preferredFeet);
    }
}