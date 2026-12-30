package com.usuup.arcanevault;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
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

/** Operator access to the procedural Dungeon dimension. */
public final class DungeonService {
    private static final int SPAWN_X = 0;
    private static final int SPAWN_Y = 64;
    private static final int SPAWN_Z = 0;
    private static final int PLATFORM_RADIUS = 2;
    private static final int SPAWN_SEARCH_RADIUS = 4;
    private static final int ENTRY_CHECK_TICKS = 30 * 20;
    private static final int RETURN_CONFIRMATION_TICKS = 15 * 20;
    private static final int MAX_DEPTH_ADD_AMOUNT = 1_000_000;
    private static final Map<UUID, Long> CHECKING_PLAYERS = new HashMap<>();
    private static final Map<UUID, BlockPos> CHECKING_SPAWNS = new HashMap<>();
    private record PendingReturn(BlockPos exit, long expiresAt) { }
    private static final Map<UUID, PendingReturn> PENDING_RETURNS = new HashMap<>();
    // GameTest mock players are intentionally absent from the real PlayerList.
    private static final Set<UUID> GAME_TEST_CHECKING_PLAYERS = new java.util.HashSet<>();

    private DungeonService() { }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                registerCommands(dispatcher));
        ServerTickEvents.END_SERVER_TICK.register(DungeonService::tickEntryChecks);
    }

    static boolean isChecking(ServerPlayer player) {
        return player != null && CHECKING_PLAYERS.containsKey(player.getUUID());
    }

    static void setCheckingForGameTest(ServerPlayer player, ServerLevel dungeon) {
        if (player == null || dungeon == null) return;
        CHECKING_PLAYERS.put(player.getUUID(), dungeon.getGameTime() + ENTRY_CHECK_TICKS);
        GAME_TEST_CHECKING_PLAYERS.add(player.getUUID());
    }

    static void clearCheckingForGameTest(ServerPlayer player) {
        if (player == null) return;
        CHECKING_PLAYERS.remove(player.getUUID());
        CHECKING_SPAWNS.remove(player.getUUID());
        GAME_TEST_CHECKING_PLAYERS.remove(player.getUUID());
    }

    private static void tickEntryChecks(MinecraftServer server) {
        expirePendingReturns(server);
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
            if (GAME_TEST_CHECKING_PLAYERS.contains(id)) continue;
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null || !player.isAlive()
                    || !player.level().dimension().equals(DungeonDimensions.DUNGEON)
                    || !(player.level() instanceof ServerLevel dungeon)) {
                CHECKING_PLAYERS.remove(id);
                CHECKING_SPAWNS.remove(id);
                continue;
            }
            tickCheckingPlayer(player, dungeon);
        }
    }

    /** The 600-tick timer is the only release gate; room work continues independently. */
    private static void tickCheckingPlayer(ServerPlayer player, ServerLevel dungeon) {
        if (player == null || dungeon == null) return;
        UUID id = player.getUUID();
        Long deadline = CHECKING_PLAYERS.get(id);
        if (deadline == null) return;

        BlockPos spawn = CHECKING_SPAWNS.getOrDefault(id, new BlockPos(SPAWN_X, SPAWN_Y, SPAWN_Z));
        double centerX = spawn.getX() + 0.5D;
        double centerZ = spawn.getZ() + 0.5D;
        if (!isInsideCheckingSpawnArea(player)) {
            player.teleportTo(dungeon, centerX, spawn.getY(), centerZ, Set.of(),
                    player.getYRot(), player.getXRot(), true);
            player.setDeltaMovement(0.0D, 0.0D, 0.0D);
        }

        long remaining = deadline - dungeon.getGameTime();
        if (remaining > 0L) {
            if (player.tickCount % 20 == 0) {
                player.sendSystemMessage(Component.literal(
                        "Checking Dungeon... " + (int) Math.ceil(remaining / 20.0D) + "s"), true);
                DungeonProgressionService.syncCheckingHud(player, (int) Math.min(Integer.MAX_VALUE, remaining));
            }
            return;
        }

        CHECKING_PLAYERS.remove(id);
        CHECKING_SPAWNS.remove(id);
        DungeonProgressionService.beginExploration(dungeon, player);
        DungeonGenerationQueue.enqueueSpawnGroup(dungeon);
        player.sendSystemMessage(Component.literal("Dungeon siap. Selamat menjelajah."), true);
    }

    /** Checking permits the full 3x3 authored spawn-room footprint, not only the center blocks. */
    private static boolean isInsideCheckingSpawnArea(ServerPlayer player) {
        return player != null && DungeonGenerator.isStaticSpawnRoomPosition(player.blockPosition());
    }

    static void beginCheckingForGameTest(ServerPlayer player, ServerLevel dungeon, BlockPos spawn) {
        if (player != null) GAME_TEST_CHECKING_PLAYERS.add(player.getUUID());
        beginChecking(player, dungeon, spawn);
    }

    static int entryCheckTicksForGameTest() { return ENTRY_CHECK_TICKS; }
    static int remainingCheckingTicks(ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel dungeon)) return 0;
        Long deadline = CHECKING_PLAYERS.get(player.getUUID());
        return deadline == null ? 0 : (int) Math.max(0L, Math.min(Integer.MAX_VALUE, deadline - dungeon.getGameTime()));
    }
    static long checkingDeadlineForGameTest(ServerPlayer player) {
        return player == null ? -1L : CHECKING_PLAYERS.getOrDefault(player.getUUID(), -1L);
    }
    static long rawCheckingRemainingTicksForGameTest(ServerPlayer player, ServerLevel level) {
        Long deadline = player == null ? null : CHECKING_PLAYERS.get(player.getUUID());
        return deadline == null || level == null ? Long.MIN_VALUE : deadline - level.getGameTime();
    }
    static void tickCheckingPlayerForGameTest(ServerPlayer player, ServerLevel dungeon) {
        tickCheckingPlayer(player, dungeon);
        if (player != null && !isChecking(player)) GAME_TEST_CHECKING_PLAYERS.remove(player.getUUID());
    }

    private static void beginChecking(ServerPlayer player, ServerLevel dungeon, BlockPos spawn) {
        if (player == null || dungeon == null || spawn == null) return;
        UUID id = player.getUUID();
        boolean firstCheck = !CHECKING_PLAYERS.containsKey(id);
        CHECKING_PLAYERS.putIfAbsent(id, dungeon.getGameTime() + ENTRY_CHECK_TICKS);
        CHECKING_SPAWNS.put(id, spawn.immutable());
        double x = spawn.getX() + 0.5D, z = spawn.getZ() + 0.5D;
        if (player.level() != dungeon || !isInsideCheckingSpawnArea(player)) {
            player.teleportTo(dungeon, x, spawn.getY(), z, Set.of(), player.getYRot(), player.getXRot(), true);
        }
        player.setDeltaMovement(0.0D, 0.0D, 0.0D);
        DungeonAtmosphereService.onPlayerEnter(player);
        DungeonRecoveryService.ensureRecoveryChest(dungeon);
        DungeonProgressionService.syncCheckingHud(player, ENTRY_CHECK_TICKS);
        if (firstCheck) player.sendSystemMessage(Component.literal(
                "Checking Dungeon... 30s. Kamu bebas bergerak di seluruh area 3×3 ruang spawn sementara dungeon diperiksa."), true);
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("arcanevault")
                .then(Commands.literal("dungeon")
                        .then(Commands.literal("confirm").executes(context -> confirmReturn(context.getSource())))
                        .then(Commands.literal("cancel").executes(context -> cancelReturn(context.getSource())))
                        .then(Commands.literal("visit")
                                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .executes(context -> visitDungeon(context.getSource())))
                        .then(Commands.literal("leave")
                                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .executes(context -> leaveDungeon(context.getSource())))
                        .then(Commands.literal("depth")
                                .then(Commands.literal("add")
                                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                        .then(Commands.argument("player", EntityArgument.player())
                                                .then(Commands.argument("amount", IntegerArgumentType.integer(1, MAX_DEPTH_ADD_AMOUNT))
                                                        .executes(context -> addPlayerDepth(context.getSource(),
                                                                EntityArgument.getPlayer(context, "player"),
                                                                IntegerArgumentType.getInteger(context, "amount")))))))
                        .then(Commands.literal("recovery")
                                .executes(context -> openRecovery(context.getSource())))));
    }

    public static boolean requestReturnConfirmation(ServerPlayer player, BlockPos exit) {
        if (player == null || exit == null || !(player.level() instanceof ServerLevel dungeon)
                || !dungeon.dimension().equals(DungeonDimensions.DUNGEON)
                || isChecking(player) || DungeonResetService.isResetting(dungeon)
                || !DungeonSafeAreaService.isInsideSafeArea(dungeon, player.blockPosition())
                || !DungeonSafeAreaService.isExitBlock(dungeon, exit)) {
            if (player != null) player.sendSystemMessage(Component.literal("Tidak bisa kembali sekarang. Pastikan kamu berada di Safe Area dan Dungeon tidak sedang diperiksa atau di-reset."));
            return false;
        }
        long expiresAt = dungeon.getGameTime() + RETURN_CONFIRMATION_TICKS;
        PENDING_RETURNS.put(player.getUUID(), new PendingReturn(exit.immutable(), expiresAt));
        player.sendSystemMessage(Component.literal(
                "Konfirmasi kembali ke lokasi sebelum masuk Dungeon: ketik /arcanevault dungeon confirm dalam 15 detik. Ketik /arcanevault dungeon cancel untuk membatalkan."));
        return true;
    }

    private static void expirePendingReturns(MinecraftServer server) {
        ServerLevel dungeon = server.getLevel(DungeonDimensions.DUNGEON);
        if (dungeon == null) {
            PENDING_RETURNS.clear();
            return;
        }
        long now = dungeon.getGameTime();
        PENDING_RETURNS.entrySet().removeIf(entry -> {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            return player == null || !player.level().dimension().equals(DungeonDimensions.DUNGEON)
                    || now > entry.getValue().expiresAt();
        });
    }

    private static int confirmReturn(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        PendingReturn pending = PENDING_RETURNS.get(player.getUUID());
        if (pending == null) {
            source.sendFailure(Component.literal("Tidak ada permintaan kembali yang menunggu konfirmasi."));
            return 0;
        }
        if (!(player.level() instanceof ServerLevel dungeon)
                || !dungeon.dimension().equals(DungeonDimensions.DUNGEON)
                || dungeon.getGameTime() > pending.expiresAt()
                || !DungeonSafeAreaService.isInsideSafeArea(dungeon, player.blockPosition())
                || !DungeonSafeAreaService.isExitBlock(dungeon, pending.exit())
                || player.distanceToSqr(pending.exit().getX() + 0.5D, pending.exit().getY() + 0.5D,
                        pending.exit().getZ() + 0.5D) > 64.0D) {
            PENDING_RETURNS.remove(player.getUUID());
            source.sendFailure(Component.literal("Konfirmasi kedaluwarsa atau kamu sudah terlalu jauh dari blok keluar. Klik kanan Crying Obsidian lagi."));
            return 0;
        }
        if (!leaveDungeonFromSafeArea(player)) {
            PENDING_RETURNS.remove(player.getUUID());
            source.sendFailure(Component.literal("Belum bisa kembali. Lokasi tujuan atau proses reset Dungeon tidak siap."));
            return 0;
        }
        PENDING_RETURNS.remove(player.getUUID());
        return 1;
    }

    private static int cancelReturn(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (PENDING_RETURNS.remove(player.getUUID()) == null) {
            source.sendFailure(Component.literal("Tidak ada permintaan kembali yang perlu dibatalkan."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Permintaan kembali dibatalkan."), false);
        return 1;
    }

    static boolean hasPendingReturnForGameTest(ServerPlayer player) {
        return player != null && PENDING_RETURNS.containsKey(player.getUUID());
    }

    public static void onDisconnect(ServerPlayer player) {
        if (player != null) PENDING_RETURNS.remove(player.getUUID());
    }

    private static int addPlayerDepth(CommandSourceStack source, ServerPlayer target, int amount) {
        if (target == null || !target.isAlive() || !(target.level() instanceof ServerLevel dungeon)
                || !dungeon.dimension().equals(DungeonDimensions.DUNGEON)) {
            source.sendFailure(Component.literal("Target harus sedang berada di UnboundDungeon."));
            return 0;
        }
        int before = DungeonProgressionService.getDepth(target);
        int after = DungeonProgressionService.addDepth(target, amount);
        source.sendSuccess(() -> Component.literal("Depth " + target.getName().getString()
                + ": " + before + " → " + after), true);
        return 1;
    }

    static int depthCommandMaximumForGameTest() { return MAX_DEPTH_ADD_AMOUNT; }

    static void registerCommandsForGameTest(CommandDispatcher<CommandSourceStack> dispatcher) {
        registerCommands(dispatcher);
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

    /** Returns a player through the Crying Obsidian route without moving them to Dungeon spawn during reset. */
    public static boolean leaveDungeonFromSafeArea(ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel dungeon)
                || !dungeon.dimension().equals(DungeonDimensions.DUNGEON)
                || isChecking(player) || DungeonResetService.isResetting(dungeon)
                || !DungeonSafeAreaService.isInsideSafeArea(dungeon, player.blockPosition())) return false;
        DungeonSavedData savedData = DungeonSavedData.get(dungeon);
        DungeonSavedData.ReturnLocation destination = savedData.getReturnLocation(player.getUUID());
        if (destination == null) return false;
        final ResourceKey<Level> destinationKey;
        try {
            destinationKey = ResourceKey.create(Registries.DIMENSION, Identifier.parse(destination.dimension()));
        } catch (IllegalArgumentException exception) {
            return false;
        }
        ServerLevel destinationLevel = dungeon.getServer().getLevel(destinationKey);
        if (destinationLevel == null) return false;
        long dungeonPlayers = dungeon.getServer().getPlayerList().getPlayers().stream()
                .filter(candidate -> candidate.level().dimension().equals(DungeonDimensions.DUNGEON))
                .count();
        if (dungeonPlayers <= 1L) return DungeonResetService.beginLastPlayerExit(dungeon, player, destination, true);
        boolean teleported = player.teleportTo(destinationLevel, destination.x(), destination.y(), destination.z(),
                Set.of(), destination.yaw(), destination.pitch(), true);
        if (!teleported) return false;
        savedData.removeReturnLocation(player.getUUID());
        DungeonProgressionService.endExploration(player);
        player.sendSystemMessage(Component.literal("Returned to your saved location."), true);
        return true;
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
                .filter(candidate -> candidate.level().dimension().equals(DungeonDimensions.DUNGEON))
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