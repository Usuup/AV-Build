package com.usuup.arcanevault;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.Set;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.List;

/** Operator access to the procedural Dungeon dimension. */
public final class DungeonService {
    private static final int SPAWN_X = 0;
    private static final int SPAWN_Y = 64;
    private static final int SPAWN_Z = 0;
    private static final int PLATFORM_RADIUS = 2;
    private static final int SPAWN_SEARCH_RADIUS = 4;
    private static final int ENTRY_CHECK_TICKS = 30 * 20;
    private static final Map<UUID, Long> CHECKING_PLAYERS = new HashMap<>();
    private static final Map<UUID, BlockPos> CHECKING_SPAWNS = new HashMap<>();

    private DungeonService() { }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                registerCommands(dispatcher));
        ServerTickEvents.END_SERVER_TICK.register(DungeonService::tickEntryChecks);
    }

    static boolean isChecking(ServerPlayer player) {
        return player != null && CHECKING_PLAYERS.containsKey(player.getUUID());
    }

    private static void tickEntryChecks(MinecraftServer server) {
        ServerLevel dungeonLevel = server.getLevel(DungeonDimensions.DUNGEON);
        if (dungeonLevel != null) {
            DungeonSavedData saved = DungeonSavedData.get(dungeonLevel);
            ServerLevel overworld = server.overworld();
            for (ServerPlayer candidate : dungeonLevel.players()) {
                UUID candidateId = candidate.getUUID();
                if (!CHECKING_PLAYERS.containsKey(candidateId) && !saved.hasReturnLocation(candidateId)) {
                    BlockPos fallback = overworld.getRespawnData().pos();
                    saved.putReturnLocation(candidateId, new DungeonSavedData.ReturnLocation(
                            overworld.dimension().identifier().toString(), fallback.getX() + 0.5D,
                            fallback.getY(), fallback.getZ() + 0.5D, candidate.getYRot(), candidate.getXRot()));
                    beginChecking(candidate, dungeonLevel, ensureArrivalPlatform(dungeonLevel));
                }
            }
        }
        for (UUID id : new java.util.ArrayList<>(CHECKING_PLAYERS.keySet())) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null || !player.isAlive()
                    || !player.level().dimension().equals(DungeonDimensions.DUNGEON)
                    || !(player.level() instanceof ServerLevel dungeon)) {
                CHECKING_PLAYERS.remove(id);
                CHECKING_SPAWNS.remove(id);
                continue;
            }

            BlockPos spawn = CHECKING_SPAWNS.getOrDefault(id, new BlockPos(SPAWN_X, SPAWN_Y, SPAWN_Z));
            double centerX = spawn.getX() + 0.5D;
            double centerZ = spawn.getZ() + 0.5D;
            double dx = player.getX() - centerX;
            double dz = player.getZ() - centerZ;
            if (dx * dx + dz * dz > 2.25D || player.getY() < spawn.getY() - 1.0D
                    || player.getY() > spawn.getY() + 3.0D) {
                player.teleportTo(dungeon, centerX, spawn.getY(), centerZ, Set.of(),
                        player.getYRot(), player.getXRot(), true);
                player.setDeltaMovement(0.0D, 0.0D, 0.0D);
            }

            long remaining = CHECKING_PLAYERS.get(id) - dungeon.getGameTime();
            if (remaining > 0L) {
                if (player.tickCount % 20 == 0) {
                    player.sendSystemMessage(Component.literal(
                            "Checking Dungeon... " + (int) Math.ceil(remaining / 20.0D) + "s"), true);
                }
                continue;
            }

            if (player.tickCount % 20 != 0) continue;
            if (!isEntryStateClean(dungeon)) {
                CHECKING_PLAYERS.put(id, dungeon.getGameTime() + 20L);
                player.sendSystemMessage(Component.literal(
                        "Checking Dungeon... menunggu area, loot, dan proses generasi benar-benar bersih."), true);
                continue;
            }

            CHECKING_PLAYERS.remove(id);
            CHECKING_SPAWNS.remove(id);
            DungeonProgressionService.beginExploration(dungeon, player);
            DungeonEquipmentService.sendCheckResult(player);
            DungeonGenerationQueue.enqueueSpawnGroup(dungeon);
            player.sendSystemMessage(Component.literal("Dungeon siap. Selamat menjelajah."), true);
        }
    }

    private static boolean isEntryStateClean(ServerLevel dungeon) {
        return isEntryStateClean(dungeon, dungeon == null ? List.of() : dungeon.players());
    }

    private static boolean isEntryStateClean(ServerLevel dungeon, List<ServerPlayer> players) {
        if (dungeon == null || DungeonResetService.isResetting(dungeon)
                || DungeonGenerationQueue.isResetLocked(dungeon)
                || DungeonGenerationQueue.hasActiveBuilder(dungeon)
                || DungeonGenerationQueue.hasReadyPendingWork(dungeon, players)) return false;
        if (!DungeonGenerator.ensureStaticSpawnRoom(dungeon)) return false;
        return DungeonMobService.auditInitialSpawnArea(dungeon);
    }

    static boolean isEntryStateCleanForGameTest(ServerLevel dungeon) {
        return isEntryStateClean(dungeon);
    }

    static boolean isEntryStateCleanForGameTest(ServerLevel dungeon, List<ServerPlayer> players) {
        return isEntryStateClean(dungeon, players);
    }

    static void beginCheckingForGameTest(ServerPlayer player, ServerLevel dungeon, BlockPos spawn) {
        beginChecking(player, dungeon, spawn);
    }

    static int entryCheckTicksForGameTest() { return ENTRY_CHECK_TICKS; }

    private static void beginChecking(ServerPlayer player, ServerLevel dungeon, BlockPos spawn) {
        if (player == null || dungeon == null || spawn == null) return;
        UUID id = player.getUUID();
        boolean firstCheck = !CHECKING_PLAYERS.containsKey(id);
        CHECKING_PLAYERS.putIfAbsent(id, dungeon.getGameTime() + ENTRY_CHECK_TICKS);
        CHECKING_SPAWNS.put(id, spawn.immutable());
        double x = spawn.getX() + 0.5D, z = spawn.getZ() + 0.5D;
        if (player.level() != dungeon || player.distanceToSqr(x, spawn.getY(), z) > 2.25D) {
            player.teleportTo(dungeon, x, spawn.getY(), z, Set.of(), player.getYRot(), player.getXRot(), true);
        }
        player.setDeltaMovement(0.0D, 0.0D, 0.0D);
        DungeonAtmosphereService.onPlayerEnter(player);
        DungeonRecoveryService.ensureRecoveryChest(dungeon);
        if (firstCheck) player.sendSystemMessage(Component.literal(
                "Checking Dungeon... 30s. Kamu ditahan di area spawn 3×3 sementara dungeon diperiksa."), true);
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("arcanevault")
                .then(Commands.literal("dungeon")
                        .then(Commands.literal("visit")
                                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .executes(context -> visitDungeon(context.getSource())))
                        .then(Commands.literal("leave")
                                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .executes(context -> leaveDungeon(context.getSource())))
                        .then(Commands.literal("recovery")
                                .executes(context -> openRecovery(context.getSource())))));
    }

    private static int openRecovery(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!(player.level() instanceof ServerLevel dungeon)
                || !dungeon.dimension().equals(DungeonDimensions.DUNGEON)) {
            source.sendFailure(Component.literal("Recovery Chest hanya bisa dibuka di UnboundDungeon."));
            return 0;
        }
        return DungeonRecoveryService.open(player, dungeon) ? 1 : 0;
    }

    public static void onRespawn(ServerPlayer oldPlayer, ServerPlayer newPlayer) {
        if (newPlayer != null && newPlayer.level() instanceof ServerLevel dungeon
                && dungeon.dimension().equals(DungeonDimensions.DUNGEON)) {
            DungeonAtmosphereService.onRespawn(newPlayer);
            beginChecking(newPlayer, dungeon, ensureArrivalPlatform(dungeon));
        }
        if (oldPlayer != null && oldPlayer.level().dimension().equals(DungeonDimensions.DUNGEON)
                && oldPlayer.level() instanceof ServerLevel dungeon) {
            if (newPlayer == null || !newPlayer.level().dimension().equals(DungeonDimensions.DUNGEON)) {
                DungeonSavedData.get(dungeon).removeReturnLocation(oldPlayer.getUUID());
            }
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

        if (DungeonResetService.isResetting(dungeon)) {
            source.sendFailure(Component.literal("Dungeon is still being cleaned. Please wait until the reset finishes."));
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
        beginChecking(player, dungeon, spawn);
        source.sendSuccess(() -> Component.literal(
                "Entered the UnboundDungeon. Dungeon checking will take up to 30 seconds."), false);
        return 1;
    }

    private static int leaveDungeon(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!player.level().dimension().equals(DungeonDimensions.DUNGEON)) {
            source.sendFailure(Component.literal("You must be in the UnboundDungeon to use this command."));
            return 0;
        }
        if (isChecking(player)) {
            source.sendFailure(Component.literal("Please wait until Checking Dungeon is complete before leaving."));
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
        return findSafeSpawn(level, spawnFeet);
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