package com.usuup.arcanevault;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class SanctuaryService {
    public static final int MINIMUM_DISTANCE_BLOCKS = 1_000;
    public static final int MINIMUM_PLAYER_DISTANCE_BLOCKS = 500;
    public static final int GENERATION_TRIGGER_DISTANCE_BLOCKS = 512;
    private static final int INITIAL_LOCATION_MAX_DISTANCE_BLOCKS = 10_000;
    private static final int INITIAL_PLAN_RETRY_INTERVAL_TICKS = 1_200;
    private static final int MAX_CHUNKS_PER_TICK = 2;
    private static final Identifier SANCTUARY_TEMPLATE_ID =
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "sanctuary");

    private static StructureTemplate cachedTemplate;
    private static TemplateData cachedTemplateData;
    private static boolean missingTemplateLogged;
    private static final Map<SiteKey, Map<Long, List<StructureTemplate.StructureBlockInfo>>> CHUNK_BLOCK_CACHE =
            new LinkedHashMap<>();

    private SanctuaryService() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(SanctuaryService::tickServer);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> clearTransientState());
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                registerCommands(dispatcher));

        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (hand != InteractionHand.MAIN_HAND || !world.dimension().equals(Level.OVERWORLD)
                    || !world.getBlockState(hit.getBlockPos()).is(Blocks.CRYING_OBSIDIAN)) {
                return InteractionResult.PASS;
            }
            if (world.isClientSide()) return InteractionResult.SUCCESS;
            if (!(player instanceof ServerPlayer serverPlayer)
                    || !isGateAnchorAt(world, hit.getBlockPos())) return InteractionResult.PASS;
            if (!OathkeeperStage3Service.canStartGateEntry(serverPlayer)) return InteractionResult.SUCCESS;

            serverPlayer.level().playSound(null, hit.getBlockPos(), SoundEvents.RESPAWN_ANCHOR_CHARGE,
                    SoundSource.BLOCKS, 0.7F, 1.25F);
            OathkeeperStage3Service.requestGateConfirmation(serverPlayer, hit.getBlockPos());
            return InteractionResult.SUCCESS;
        });
    }

    public static void onPlayerJoin(ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel level)
                || !level.dimension().equals(Level.OVERWORLD)) return;
        SanctuarySavedData data = SanctuarySavedData.get(level.getServer());
        if (data.getSites().isEmpty()) tryCreateInitialPlan(level);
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
                                            Vec3 position = Vec3Argument.getVec3(context, "position");
                                            return place(context.getSource(), position.x, position.z);
                                        })))));
    }

    private static TemplateData loadTemplate(ServerLevel level) {
        if (level == null) return null;
        Optional<StructureTemplate> optional =
                level.getServer().getStructureTemplateManager().get(SANCTUARY_TEMPLATE_ID);
        if (optional.isEmpty()) {
            if (!missingTemplateLogged) {
                ArcaneVault.LOGGER.warn("Sanctuary generation is disabled until data/arcanevault/structure/sanctuary.nbt is installed.");
                missingTemplateLogged = true;
            }
            return null;
        }

        StructureTemplate template = optional.get();
        if (cachedTemplate == template && cachedTemplateData != null) return cachedTemplateData;

        StructurePlaceSettings settings = new StructurePlaceSettings();
        List<StructureTemplate.StructureBlockInfo> blocks = new ArrayList<>();
        for (var block : BuiltInRegistries.BLOCK) {
            if (block == Blocks.AIR) continue;
            blocks.addAll(template.filterBlocks(BlockPos.ZERO, settings, block, false));
        }
        if (blocks.isEmpty()) {
            ArcaneVault.LOGGER.error("The Sanctuary structure template {} contains no placeable blocks.", SANCTUARY_TEMPLATE_ID);
            return null;
        }

        List<BlockPos> markers = template.filterBlocks(BlockPos.ZERO, settings, Blocks.CRYING_OBSIDIAN, false)
                .stream().map(info -> info.pos().immutable()).toList();
        BlockPos anchorLocal = selectAnchorLocal(markers, template.getSize());
        if (anchorLocal == null) {
            ArcaneVault.LOGGER.error("The Sanctuary structure template {} must contain at least one minecraft:crying_obsidian marker.",
                    SANCTUARY_TEMPLATE_ID);
            return null;
        }

        int minY = blocks.stream().mapToInt(info -> info.pos().getY()).min().orElse(0);
        TemplateData data = new TemplateData(template, List.copyOf(blocks), anchorLocal, minY,
                template.getSize().getX(), template.getSize().getY(), template.getSize().getZ());
        cachedTemplate = template;
        cachedTemplateData = data;
        CHUNK_BLOCK_CACHE.clear();
        missingTemplateLogged = false;
        ArcaneVault.LOGGER.info("Loaded Sanctuary template {} ({} x {} x {}); dynamic crying-obsidian anchor at {}.",
                SANCTUARY_TEMPLATE_ID, data.sizeX(), data.sizeY(), data.sizeZ(), anchorLocal);
        return data;
    }

    private static BlockPos selectAnchorLocal(List<BlockPos> markers, net.minecraft.core.Vec3i size) {
        if (markers == null || markers.isEmpty() || size == null) return null;
        double centerX = (size.getX() - 1) * 0.5D;
        double centerY = (size.getY() - 1) * 0.5D;
        double centerZ = (size.getZ() - 1) * 0.5D;
        return markers.stream().min(Comparator
                .comparingDouble((BlockPos pos) -> squaredDistance(pos.getX() - centerX,
                        pos.getY() - centerY, pos.getZ() - centerZ))
                .thenComparingInt(BlockPos::getX)
                .thenComparingInt(BlockPos::getY)
                .thenComparingInt(BlockPos::getZ)).map(BlockPos::immutable).orElse(null);
    }

    private static boolean tryCreateInitialPlan(ServerLevel level) {
        if (level == null || !level.dimension().equals(Level.OVERWORLD)) return false;
        SanctuarySavedData data = SanctuarySavedData.get(level.getServer());
        if (!data.getSites().isEmpty()) return false;
        TemplateData template = loadTemplate(level);
        if (template == null) return false;

        BlockPos spawn = level.getRespawnData().pos();
        for (int attempt = 0; attempt < 64; attempt++) {
            double angle = level.getRandom().nextDouble() * Math.PI * 2.0D;
            int distance = MINIMUM_DISTANCE_BLOCKS
                    + level.getRandom().nextInt(INITIAL_LOCATION_MAX_DISTANCE_BLOCKS - MINIMUM_DISTANCE_BLOCKS + 1);
            int anchorX = spawn.getX() + (int) Math.round(Math.cos(angle) * distance);
            int anchorZ = spawn.getZ() + (int) Math.round(Math.sin(angle) * distance);
            if (createSite(level, anchorX, anchorZ, template)) return true;
        }
        ArcaneVault.LOGGER.warn("Could not select an initial Sanctuary location after 64 candidates; will retry later.");
        return false;
    }

    private static boolean isWithinGenerationDistance(BlockPos anchor, BlockPos player) {
        return horizontalDistanceSquared(anchor, player)
                <= (long) GENERATION_TRIGGER_DISTANCE_BLOCKS * GENERATION_TRIGGER_DISTANCE_BLOCKS;
    }

    private static int locate(CommandSourceStack source) {
        if (!source.getLevel().dimension().equals(Level.OVERWORLD)) {
            source.sendFailure(Component.literal("Sanctuary locations are stored in the Overworld."));
            return 0;
        }
        List<SanctuarySavedData.Site> sites = SanctuarySavedData.get(source.getServer()).getSites();
        if (sites.isEmpty()) {
            source.sendFailure(Component.literal("No Sanctuary site has been planned. Ensure sanctuary.nbt is installed, then rejoin."));
            return 0;
        }
        Vec3 position = source.getPosition();
        SanctuarySavedData.Site nearest = sites.stream().min(Comparator.comparingDouble(site ->
                squaredDistance(site.anchorX() - position.x, site.anchorZ() - position.z))).orElseThrow();
        String status = nearest.complete() ? "generated"
                : nearest.generationStarted() ? "generation started; waiting for naturally loaded chunks"
                : "planned; generation starts within " + GENERATION_TRIGGER_DISTANCE_BLOCKS + " blocks";
        source.sendSuccess(() -> Component.literal("Nearest Sanctuary anchor: "
                + nearest.anchorX() + " " + nearest.anchorY() + " " + nearest.anchorZ()
                + " (" + status + "; total sites: " + sites.size() + ").").withStyle(ChatFormatting.AQUA), false);
        return 1;
    }

    private static int place(CommandSourceStack source, double x, double z) {
        ServerLevel level = source.getLevel();
        if (!level.dimension().equals(Level.OVERWORLD)) {
            source.sendFailure(Component.literal("Use /arcanevault sanctuary place in the Overworld."));
            return 0;
        }
        TemplateData template = loadTemplate(level);
        if (template == null) {
            source.sendFailure(Component.literal("Missing or invalid data/arcanevault/structure/sanctuary.nbt."));
            return 0;
        }
        int anchorX = net.minecraft.util.Mth.floor(x);
        int anchorZ = net.minecraft.util.Mth.floor(z);
        if (!createSite(level, anchorX, anchorZ, template)) {
            source.sendFailure(Component.literal("Sanctuary rejected: its anchor must be at least 1,000 blocks from world spawn, 500 blocks from every player, and the full template must fit inside the world border."));
            return 0;
        }
        SanctuarySavedData.Site site = SanctuarySavedData.get(level.getServer()).getSites().getLast();
        source.sendSuccess(() -> Component.literal("Registered Sanctuary at "
                + site.anchorX() + " " + site.anchorY() + " " + site.anchorZ()
                + ". Generation starts within " + GENERATION_TRIGGER_DISTANCE_BLOCKS
                + " blocks; chunks are placed only when naturally loaded.").withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static boolean createSite(ServerLevel level, int anchorX, int anchorZ, TemplateData template) {
        if (level == null || template == null) return false;
        int originX = anchorX - template.anchorLocal().getX();
        int originZ = anchorZ - template.anchorLocal().getZ();
        int surfaceY = level.getChunkSource().getGenerator().getBaseHeight(originX, originZ,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, level, level.getChunkSource().randomState()) - 1;
        int originY = surfaceY + 1 - template.minY();
        BlockPos origin = new BlockPos(originX, originY, originZ);
        BlockPos anchor = origin.offset(template.anchorLocal());

        SanctuarySavedData data = SanctuarySavedData.get(level.getServer());
        if (!isLocationAllowed(anchor, level.getRespawnData().pos())
                || data.hasAnchor(anchor)
                || !isFootprintAtLeastDistanceFromPlayers(origin, template, level.players())
                || !isInsideWorldBorder(level, origin, template)
                || originY < level.getMinY() || originY + template.sizeY() > level.getMaxY()
                || overlapsExistingSite(origin, template, data.getSites())) {
            return false;
        }

        long seed = level.getSeed() ^ anchor.asLong();
        SanctuarySavedData.Site site = new SanctuarySavedData.Site(anchor.getX(), anchor.getY(), anchor.getZ(),
                origin.getX(), origin.getY(), origin.getZ(), template.sizeX(), template.sizeY(), template.sizeZ(),
                seed, List.of(), false, false, false);
        return data.addSite(site);
    }

    private static boolean isLocationAllowed(BlockPos anchor, BlockPos worldSpawn) {
        return anchor != null && worldSpawn != null
                && horizontalDistanceSquared(anchor, worldSpawn)
                >= (long) MINIMUM_DISTANCE_BLOCKS * MINIMUM_DISTANCE_BLOCKS;
    }

    private static long horizontalDistanceSquared(BlockPos first, BlockPos second) {
        long dx = (long) first.getX() - second.getX();
        long dz = (long) first.getZ() - second.getZ();
        return dx * dx + dz * dz;
    }

    private static boolean isFootprintAtLeastDistanceFromPlayers(BlockPos origin, TemplateData template,
                                                                  List<ServerPlayer> players) {
        int minX = origin.getX();
        int maxX = minX + template.sizeX() - 1;
        int minZ = origin.getZ();
        int maxZ = minZ + template.sizeZ() - 1;
        long minimumSquared = (long) MINIMUM_PLAYER_DISTANCE_BLOCKS * MINIMUM_PLAYER_DISTANCE_BLOCKS;
        for (ServerPlayer player : players) {
            if (!player.isAlive()) continue;
            BlockPos pos = player.blockPosition();
            int dx = pos.getX() < minX ? minX - pos.getX() : pos.getX() > maxX ? pos.getX() - maxX : 0;
            int dz = pos.getZ() < minZ ? minZ - pos.getZ() : pos.getZ() > maxZ ? pos.getZ() - maxZ : 0;
            if ((long) dx * dx + (long) dz * dz < minimumSquared) return false;
        }
        return true;
    }

    private static boolean isInsideWorldBorder(ServerLevel level, BlockPos origin, TemplateData template) {
        BlockPos farCorner = origin.offset(template.sizeX() - 1, 0, template.sizeZ() - 1);
        return level.getWorldBorder().isWithinBounds(origin)
                && level.getWorldBorder().isWithinBounds(farCorner);
    }

    private static boolean overlapsExistingSite(BlockPos origin, TemplateData template,
                                                 List<SanctuarySavedData.Site> sites) {
        int maxX = origin.getX() + template.sizeX() - 1;
        int maxZ = origin.getZ() + template.sizeZ() - 1;
        for (SanctuarySavedData.Site site : sites) {
            int otherMaxX = site.originX() + site.sizeX() - 1;
            int otherMaxZ = site.originZ() + site.sizeZ() - 1;
            boolean separated = maxX < site.originX() || otherMaxX < origin.getX()
                    || maxZ < site.originZ() || otherMaxZ < origin.getZ();
            if (!separated) return true;
        }
        return false;
    }

    private static void tickServer(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (level.getGameTime() % 20L != 0L) return;
        TemplateData template = loadTemplate(level);
        if (template == null) return;

        SanctuarySavedData data = SanctuarySavedData.get(server);
        for (SanctuarySavedData.Site site : data.getSites()) {
            BlockPos anchor = site.anchor();
            if (!site.generationStarted()) {
                boolean nearby = level.players().stream().filter(ServerPlayer::isAlive)
                        .anyMatch(player -> isWithinGenerationDistance(anchor, player.blockPosition()));
                if (!nearby || !data.markGenerationStarted(anchor)) continue;
                ArcaneVault.LOGGER.info("Sanctuary generation started at {}, {}, {} after a player entered the {}-block trigger radius.",
                        anchor.getX(), anchor.getY(), anchor.getZ(), GENERATION_TRIGGER_DISTANCE_BLOCKS);
            }
            SanctuarySavedData.Site current = data.getSite(anchor);
            if (current != null && current.generationStarted() && !current.complete()) {
                processLoadedChunks(level, current, template, data);
            }
        }

        if (level.getGameTime() % INITIAL_PLAN_RETRY_INTERVAL_TICKS == 0L
                && data.getSites().isEmpty() && !level.players().isEmpty()) {
            tryCreateInitialPlan(level);
        }
    }

    private static void processLoadedChunks(ServerLevel level, SanctuarySavedData.Site site,
                                            TemplateData template, SanctuarySavedData data) {
        Map<Long, List<StructureTemplate.StructureBlockInfo>> chunkBlocks = getChunkBlocks(site, template);
        if (!site.preflightComplete()) {
            if (!areAllChunksLoaded(level, chunkBlocks.keySet())) return;
            if (!preflightSite(level, site, template)) {
                data.removeSite(site.anchor());
                ArcaneVault.LOGGER.warn("Rejected Sanctuary candidate at {}, {}, {}: at least one block position is occupied, contains fluid/block entity, or lies outside safe world bounds. No part was placed.",
                        site.anchorX(), site.anchorY(), site.anchorZ());
                tryCreateInitialPlan(level);
                return;
            }
            data.markPreflightComplete(site.anchor());
            site = data.getSite(site.anchor());
            if (site == null) return;
        }
        int processed = 0;
        for (Map.Entry<Long, List<StructureTemplate.StructureBlockInfo>> entry : chunkBlocks.entrySet()) {
            long key = entry.getKey();
            if (site.hasCompletedChunk(key)) continue;
            ChunkPos chunkPos = unpackChunk(key);
            if (level.getChunkSource().getChunkNow(chunkPos.x(), chunkPos.z()) == null) continue;

            placeChunk(level, site.origin(), entry.getValue());
            data.markChunkGenerated(site.anchor(), key);
            processed++;
            if (processed >= MAX_CHUNKS_PER_TICK) break;
        }

        SanctuarySavedData.Site refreshed = data.getSite(site.anchor());
        if (refreshed != null && refreshed.completedChunks().size() >= chunkBlocks.size()) {
            data.markComplete(site.anchor());
            ArcaneVault.LOGGER.info("Sanctuary generation completed at {}, {}, {} ({} chunks).",
                    site.anchorX(), site.anchorY(), site.anchorZ(), chunkBlocks.size());
        }
    }

    private static Map<Long, List<StructureTemplate.StructureBlockInfo>> getChunkBlocks(
            SanctuarySavedData.Site site, TemplateData template) {
        SiteKey key = new SiteKey(site.anchorX(), site.anchorY(), site.anchorZ());
        return CHUNK_BLOCK_CACHE.computeIfAbsent(key, ignored -> {
            Map<Long, List<StructureTemplate.StructureBlockInfo>> grouped = new LinkedHashMap<>();
            for (StructureTemplate.StructureBlockInfo info : template.blocks()) {
                BlockPos local = info.pos();
                int worldX = site.originX() + local.getX();
                int worldZ = site.originZ() + local.getZ();
                long chunkKey = packChunk(worldX >> 4, worldZ >> 4);
                grouped.computeIfAbsent(chunkKey, unused -> new ArrayList<>()).add(info);
            }
            Map<Long, List<StructureTemplate.StructureBlockInfo>> immutable = new LinkedHashMap<>();
            grouped.forEach((chunk, blocks) -> immutable.put(chunk, List.copyOf(blocks)));
            return immutable;
        });
    }

    private static boolean areAllChunksLoaded(ServerLevel level, java.util.Set<Long> chunks) {
        for (long key : chunks) {
            ChunkPos chunk = unpackChunk(key);
            if (level.getChunkSource().getChunkNow(chunk.x(), chunk.z()) == null) return false;
        }
        return true;
    }

    private static boolean preflightSite(ServerLevel level, SanctuarySavedData.Site site, TemplateData template) {
        for (StructureTemplate.StructureBlockInfo info : template.blocks()) {
            BlockPos target = site.origin().offset(info.pos());
            if (target.getY() < level.getMinY() || target.getY() >= level.getMaxY()
                    || !level.getWorldBorder().isWithinBounds(target)) return false;
            BlockState existing = level.getBlockState(target);
            if (!canReplace(existing) || level.getBlockEntity(target) != null) return false;
        }
        return true;
    }

    private static void placeChunk(ServerLevel level, BlockPos origin,
                                   List<StructureTemplate.StructureBlockInfo> blocks) {
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(ArcaneVault.LOGGER)) {
            for (StructureTemplate.StructureBlockInfo info : blocks) {
                BlockPos target = origin.offset(info.pos());
                if (target.getY() < level.getMinY() || target.getY() >= level.getMaxY()) continue;
                BlockState existing = level.getBlockState(target);
                if (!canReplace(existing) || level.getBlockEntity(target) != null) continue;
                if (!level.setBlock(target, info.state(), 3)) continue;

                if (info.nbt() != null) {
                    BlockEntity blockEntity = level.getBlockEntity(target);
                    if (blockEntity != null) {
                        blockEntity.loadWithComponents(TagValueInput.create(
                                reporter.forChild(blockEntity.problemPath()), level.registryAccess(), info.nbt().copy()));
                        blockEntity.setChanged();
                    }
                }
            }
        }
    }

    private static boolean canReplace(BlockState state) {
        return state != null && state.getFluidState().isEmpty() && (state.isAir() || state.canBeReplaced());
    }

    private static long packChunk(int x, int z) {
        return ((long) x & 0xffffffffL) | ((long) z << 32);
    }

    private static ChunkPos unpackChunk(long key) {
        return new ChunkPos((int) (key & 0xffffffffL), (int) (key >> 32));
    }

    private static double squaredDistance(double x, double z) {
        return x * x + z * z;
    }

    private static double squaredDistance(double x, double y, double z) {
        return x * x + y * y + z * z;
    }

    private static void clearTransientState() {
        cachedTemplate = null;
        cachedTemplateData = null;
        missingTemplateLogged = false;
        CHUNK_BLOCK_CACHE.clear();
    }

    static boolean isGateAnchorAt(Level world, BlockPos pos) {
        if (!(world instanceof ServerLevel level) || pos == null
                || !level.dimension().equals(Level.OVERWORLD)
                || !level.getBlockState(pos).is(Blocks.CRYING_OBSIDIAN)) return false;
        return SanctuarySavedData.get(level.getServer()).hasAnchor(pos);
    }

    static BlockPos findNearbyGate(ServerLevel level, ServerPlayer player) {
        if (level == null || player == null || !level.dimension().equals(Level.OVERWORLD)) return null;
        BlockPos nearest = null;
        double best = 64.0001D;
        for (SanctuarySavedData.Site site : SanctuarySavedData.get(level.getServer()).getSites()) {
            BlockPos anchor = site.anchor();
            if (level.getChunkSource().getChunkNow(anchor.getX() >> 4, anchor.getZ() >> 4) == null
                    || !level.getBlockState(anchor).is(Blocks.CRYING_OBSIDIAN)) continue;
            double distance = player.distanceToSqr(anchor.getX() + 0.5D, anchor.getY() + 0.5D,
                    anchor.getZ() + 0.5D);
            if (distance <= 64.0D && distance < best) {
                nearest = anchor;
                best = distance;
            }
        }
        return nearest;
    }

    static boolean isWithinGenerationDistanceForGameTest(BlockPos anchor, BlockPos player) {
        return isWithinGenerationDistance(anchor, player);
    }

    static boolean isFootprintAtLeastDistanceFromPlayerForGameTest(BlockPos origin,
                                                                         int sizeX, int sizeZ,
                                                                         BlockPos player) {
        int minX = origin.getX();
        int maxX = minX + sizeX - 1;
        int minZ = origin.getZ();
        int maxZ = minZ + sizeZ - 1;
        int dx = player.getX() < minX ? minX - player.getX()
                : player.getX() > maxX ? player.getX() - maxX : 0;
        int dz = player.getZ() < minZ ? minZ - player.getZ()
                : player.getZ() > maxZ ? player.getZ() - maxZ : 0;
        long minimumSquared = (long) MINIMUM_PLAYER_DISTANCE_BLOCKS * MINIMUM_PLAYER_DISTANCE_BLOCKS;
        return (long) dx * dx + (long) dz * dz >= minimumSquared;
    }

    static boolean isLocationAllowedForGameTest(BlockPos anchor, BlockPos spawn) {
        return isLocationAllowed(anchor, spawn);
    }

    static BlockPos selectAnchorLocalForGameTest(List<BlockPos> markers, int sizeX, int sizeY, int sizeZ) {
        return selectAnchorLocal(markers, new net.minecraft.core.Vec3i(sizeX, sizeY, sizeZ));
    }

    static boolean canReplaceForGameTest(BlockState state) {
        return canReplace(state);
    }

    static boolean canReplaceAllForGameTest(List<BlockState> states) {
        return states != null && states.stream().allMatch(SanctuaryService::canReplace);
    }

    static long packChunkForGameTest(int x, int z) {
        return packChunk(x, z);
    }

    static ChunkPos unpackChunkForGameTest(long key) {
        return unpackChunk(key);
    }

    private record TemplateData(StructureTemplate template,
                                List<StructureTemplate.StructureBlockInfo> blocks,
                                BlockPos anchorLocal, int minY,
                                int sizeX, int sizeY, int sizeZ) {
    }

    private record SiteKey(int anchorX, int anchorY, int anchorZ) {
    }
}
