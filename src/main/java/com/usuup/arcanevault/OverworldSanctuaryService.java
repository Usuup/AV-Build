package com.usuup.arcanevault;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.ProblemReporter;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public final class OverworldSanctuaryService {
    public static final int MINIMUM_DISTANCE_BLOCKS = 5_000;
    public static final int MINIMUM_PLAYER_DISTANCE_BLOCKS = 500;
    public static final int TEMPLATE_WIDTH = 98;
    public static final int TEMPLATE_HEIGHT = 135;
    public static final int TEMPLATE_FLOOR_LOCAL_Y = 120;
    public static final int FRAGMENT_SIZE = 5;
    public static final int SOURCE_TILE_COUNT = (TEMPLATE_WIDTH + FRAGMENT_SIZE - 1) / FRAGMENT_SIZE;
    public static final int SCATTER_GRID_SIZE = 21;
    public static final int SCATTER_SLOT_SPACING = 7;
    public static final int SCATTER_FIELD_SIZE = SCATTER_GRID_SIZE * SCATTER_SLOT_SPACING;
    public static final int SCATTER_FIELD_HALF = SCATTER_FIELD_SIZE / 2;
    private static final int FRAGMENT_COUNT = SOURCE_TILE_COUNT * SOURCE_TILE_COUNT;
    private static final long MINIMUM_DISTANCE_SQUARED = (long) MINIMUM_DISTANCE_BLOCKS * MINIMUM_DISTANCE_BLOCKS;
    private static final long MINIMUM_PLAYER_DISTANCE_SQUARED = (long) MINIMUM_PLAYER_DISTANCE_BLOCKS * MINIMUM_PLAYER_DISTANCE_BLOCKS;
    private static final Identifier TEMPLATE_ID = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "oathkeeper_arena");
    private static final int INITIAL_PLAN_RETRY_INTERVAL_TICKS = 1_200;
    public static final int GENERATION_TRIGGER_DISTANCE_BLOCKS = 512;
    private static final int INITIAL_LOCATION_MAX_DISTANCE_BLOCKS = 10_000;
    private static final int GATE_OFFSET_Z = 38;
    private static final int GATE_RUNE_COUNT = 5;
    private static final String GATE_SWORD_NAME = "ArcaneVault Sanctuary Gate Sword";
    private static final Map<UUID, GateActivation> GATE_ACTIVATIONS = new HashMap<>();
    private static final Map<PlanKey, List<FragmentPlacement>> SCATTER_LAYOUT_CACHE = new HashMap<>();
    private static final int MAX_PLACEMENT_OPERATIONS_PER_TICK = 2;
    private static final ConcurrentLinkedQueue<Long> CHUNK_LOAD_QUEUE = new ConcurrentLinkedQueue<>();
    private static final Set<Long> QUEUED_CHUNK_LOADS = ConcurrentHashMap.newKeySet();
    private static final Set<Long> PROCESSED_GATE_POSITIONS = ConcurrentHashMap.newKeySet();
    private static final ArrayDeque<FragmentJob> FRAGMENT_QUEUE = new ArrayDeque<>();
    private static final Set<FragmentJob> QUEUED_FRAGMENT_JOBS = new HashSet<>();
    private static StructureTemplate cachedFragmentTemplate;
    private static Map<Integer, List<StructureTemplate.StructureBlockInfo>> cachedFragmentBlocks;
    private static final class GateActivation {
        final BlockPos anchor; final long startedAt; int litRunes;
        GateActivation(BlockPos anchor,long startedAt){this.anchor=anchor.immutable();this.startedAt=startedAt;}
    }

    private OverworldSanctuaryService() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(OverworldSanctuaryService::tickServer);
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> onChunkLoad(level, chunk));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> clearTransientState());
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> registerCommands(dispatcher));
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (hand != InteractionHand.MAIN_HAND || !world.dimension().equals(Level.OVERWORLD)
                    || !isGateAnchorAt(world, hit.getBlockPos())) return InteractionResult.PASS;
            if (world.isClientSide()) return InteractionResult.SUCCESS;
            if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
            if (!OathkeeperStage3Service.canStartGateEntry(serverPlayer) || GATE_ACTIVATIONS.containsKey(serverPlayer.getUUID()))
                return InteractionResult.SUCCESS;
            GATE_ACTIVATIONS.put(serverPlayer.getUUID(), new GateActivation(hit.getBlockPos(), world.getGameTime()));
            serverPlayer.sendSystemMessage(Component.literal("The Oathbound Gate awakens. Five emblems answer your blade...")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
            return InteractionResult.SUCCESS;
        });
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

    public static void onPlayerJoin(ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel level)
                || !level.dimension().equals(Level.OVERWORLD)) return;
        OverworldSanctuarySavedData data = OverworldSanctuarySavedData.get(level.getServer());
        if (!data.getLocations().isEmpty()) return;
        tryCreateInitialPlan(level);
    }

    private static boolean tryCreateInitialPlan(ServerLevel level) {
        if (level == null || !level.dimension().equals(Level.OVERWORLD)) return false;
        OverworldSanctuarySavedData data = OverworldSanctuarySavedData.get(level.getServer());
        if (!data.getLocations().isEmpty()) return false;
        BlockPos spawn = level.getRespawnData().pos();
        for (int attempt = 0; attempt < 64; attempt++) {
            double angle = level.getRandom().nextDouble() * Math.PI * 2.0D;
            int distance = MINIMUM_DISTANCE_BLOCKS
                    + level.getRandom().nextInt(INITIAL_LOCATION_MAX_DISTANCE_BLOCKS - MINIMUM_DISTANCE_BLOCKS + 1);
            int x = spawn.getX() + (int) Math.round(Math.cos(angle) * distance);
            int z = spawn.getZ() + (int) Math.round(Math.sin(angle) * distance);
            int floorY = level.getChunkSource().getGenerator().getBaseHeight(x, z,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, level, level.getChunkSource().randomState()) - 1;
            if (createSanctuaryPlan(level, new BlockPos(x, floorY, z))) return true;
        }
        ArcaneVault.LOGGER.warn("Could not select an initial Overworld Sanctuary location after 64 candidates; will retry later.");
        return false;
    }

    private static boolean isWithinGenerationDistance(BlockPos location, BlockPos player) {
        long dx = (long) location.getX() - player.getX();
        long dz = (long) location.getZ() - player.getZ();
        long triggerSquared = (long) GENERATION_TRIGGER_DISTANCE_BLOCKS * GENERATION_TRIGGER_DISTANCE_BLOCKS;
        return dx * dx + dz * dz <= triggerSquared;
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
        OverworldSanctuarySavedData.Plan nearestPlan = OverworldSanctuarySavedData.get(source.getServer())
                .getPlan(nearest.x(), nearest.y(), nearest.z());
        String generationStatus = nearestPlan == null ? "legacy location"
                : nearestPlan.generationStarted() ? "generation started; resumes as chunks load"
                : "planned; generation starts within " + GENERATION_TRIGGER_DISTANCE_BLOCKS + " blocks";
        source.sendSuccess(() -> Component.literal("Nearest Void Arena Sanctuary: "
                + nearest.x() + " " + nearest.y() + " " + nearest.z()
                + " (" + generationStatus + "; total recorded: " + locations.size() + ").")
                .withStyle(ChatFormatting.AQUA), false);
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
        if (!level.hasChunkAt(new BlockPos(blockX, level.getMinY(), blockZ))) {
            source.sendFailure(Component.literal("The target chunk must already be loaded; Sanctuary placement never force-loads chunks."));
            return 0;
        }
        int floorY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, blockX, blockZ) - 1;
        BlockPos center = new BlockPos(blockX, floorY, blockZ);
        if (!createSanctuaryPlan(level, center)) {
            source.sendFailure(Component.literal("Sanctuary plan rejected: it must be 5,000+ blocks from world spawn and other Sanctuaries, 500+ blocks from every player, and inside the world border."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Registered Scattered Ruins plan at "
                + center.getX() + " " + center.getY() + " " + center.getZ()
                + ". Generation begins within " + GENERATION_TRIGGER_DISTANCE_BLOCKS
                + " blocks; unloaded chunks are processed when naturally loaded.").withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static void tickServer(MinecraftServer server) {
        ServerLevel level = server.overworld();
        tickGateActivations(server, level);
        processChunkLoadQueue(level, 1);
        processFragmentQueue(level, MAX_PLACEMENT_OPERATIONS_PER_TICK - 1);
        OverworldSanctuarySavedData data = OverworldSanctuarySavedData.get(server);

        for (OverworldSanctuarySavedData.Plan plan : data.getPlans()) {
            if (plan.generationStarted()) continue;
            boolean nearby = level.players().stream().filter(ServerPlayer::isAlive)
                    .anyMatch(player -> isWithinGenerationDistance(
                            new BlockPos(plan.x(), plan.y(), plan.z()), player.blockPosition()));
            if (!nearby || !data.markGenerationStarted(plan.x(), plan.y(), plan.z())) continue;
            OverworldSanctuarySavedData.Plan startedPlan = data.getPlan(plan.x(), plan.y(), plan.z());
            queueLoadedPlanChunks(level, startedPlan);
            ArcaneVault.LOGGER.info("Lazy Sanctuary generation started at {}, {}, {} after a player entered the {}-block trigger radius.",
                    plan.x(), plan.y(), plan.z(), GENERATION_TRIGGER_DISTANCE_BLOCKS);
        }

        if (level.getGameTime() % INITIAL_PLAN_RETRY_INTERVAL_TICKS == 0L
                && data.getLocations().isEmpty() && !level.players().isEmpty()) {
            tryCreateInitialPlan(level);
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

    private static boolean createSanctuaryPlan(ServerLevel level, BlockPos center) {
        if (level == null || center == null) return false;
        OverworldSanctuarySavedData data = OverworldSanctuarySavedData.get(level.getServer());
        if (!isLocationAllowed(center, level.getRespawnData().pos(), data.getLocations())
                || !isFootprintAtLeastDistanceFromPlayers(center, level.players())
                || !isInsideWorldBorder(level, center)) return false;

        Optional<StructureTemplate> optional = level.getServer().getStructureTemplateManager().get(TEMPLATE_ID);
        if (optional.isEmpty()) {
            ArcaneVault.LOGGER.warn("Cannot register Overworld Sanctuary: missing structure template {}.", TEMPLATE_ID);
            return false;
        }
        StructureTemplate template = optional.get();
        var size = template.getSize();
        if (size.getX() != TEMPLATE_WIDTH || size.getY() != TEMPLATE_HEIGHT || size.getZ() != TEMPLATE_WIDTH) {
            ArcaneVault.LOGGER.warn("Cannot register Overworld Sanctuary: oathkeeper_arena template has unexpected size {}.", size);
            return false;
        }

        long seed = level.getSeed() ^ center.asLong();
        if (!data.addPlan(center.getX(), center.getY(), center.getZ(), seed)) return false;
        SCATTER_LAYOUT_CACHE.remove(new PlanKey(center.getX(), center.getY(), center.getZ(), seed));
        return true;
    }

    private static void onChunkLoad(ServerLevel level, LevelChunk chunk) {
        if (level == null || !level.dimension().equals(Level.OVERWORLD) || chunk == null) return;
        enqueueChunkLoadCandidate(chunk.getPos());
    }

    private static void enqueueChunkLoadCandidate(ChunkPos chunkPos) {
        if (chunkPos == null) return;
        long key = ((long) chunkPos.x() & 0xffffffffL) | ((long) chunkPos.z() << 32);
        if (QUEUED_CHUNK_LOADS.add(key)) CHUNK_LOAD_QUEUE.add(key);
    }

    private static int processChunkLoadQueue(ServerLevel level, int budget) {
        if (level == null || budget <= 0 || !level.dimension().equals(Level.OVERWORLD)) return 0;
        int processed = 0;
        while (processed < budget) {
            Long key = CHUNK_LOAD_QUEUE.poll();
            if (key == null) break;
            QUEUED_CHUNK_LOADS.remove(key);
            ChunkPos chunkPos = new ChunkPos((int) (key & 0xffffffffL), (int) (key >> 32));
            enqueueReadyFragments(level, chunkPos);
            ensureLoadedGates(level, chunkPos);
            processed++;
        }
        return processed;
    }

    private static void queueLoadedPlanChunks(ServerLevel level, OverworldSanctuarySavedData.Plan plan) {
        if (level == null || plan == null) return;
        BlockPos fieldCenter = gateAnchor(new BlockPos(plan.x(), plan.y(), plan.z()));
        int minX = fieldCenter.getX() - SCATTER_FIELD_HALF;
        int maxX = minX + SCATTER_FIELD_SIZE - 1;
        int minZ = fieldCenter.getZ() - SCATTER_FIELD_HALF;
        int maxZ = minZ + SCATTER_FIELD_SIZE - 1;
        for (int chunkX = minX >> 4; chunkX <= maxX >> 4; chunkX++) {
            for (int chunkZ = minZ >> 4; chunkZ <= maxZ >> 4; chunkZ++) {
                enqueueChunkLoadCandidate(new ChunkPos(chunkX, chunkZ));
            }
        }
    }

    private static void enqueueReadyFragments(ServerLevel level, ChunkPos changedChunk) {
        if (level == null || !level.dimension().equals(Level.OVERWORLD)) return;
        OverworldSanctuarySavedData data = OverworldSanctuarySavedData.get(level.getServer());
        for (OverworldSanctuarySavedData.Plan plan : data.getPlans()) {
            if (!plan.generationStarted()) continue;
            for (FragmentPlacement fragment : getScatterLayout(plan)) {
                if (data.isFragmentGenerated(plan.x(), plan.y(), plan.z(), fragment.fragmentId())) continue;
                FragmentJob job = new FragmentJob(plan.x(), plan.y(), plan.z(), plan.seed(), fragment.fragmentId());
                if (QUEUED_FRAGMENT_JOBS.contains(job)) continue;
                if (changedChunk != null && !fragmentIntersectsChunk(fragment, changedChunk)) continue;
                if (!isAreaLoaded(level, fragment.minX(), fragment.minZ(),
                        fragment.minX() + FRAGMENT_SIZE - 1, fragment.minZ() + FRAGMENT_SIZE - 1, plan.y())) continue;
                QUEUED_FRAGMENT_JOBS.add(job);
                FRAGMENT_QUEUE.addLast(job);
            }
        }
    }

    private static boolean fragmentIntersectsChunk(FragmentPlacement fragment, ChunkPos chunk) {
        int chunkMinX = chunk.getMinBlockX();
        int chunkMaxX = chunkMinX + 15;
        int chunkMinZ = chunk.getMinBlockZ();
        int chunkMaxZ = chunkMinZ + 15;
        return fragment.minX() <= chunkMaxX && fragment.minX() + FRAGMENT_SIZE - 1 >= chunkMinX
                && fragment.minZ() <= chunkMaxZ && fragment.minZ() + FRAGMENT_SIZE - 1 >= chunkMinZ;
    }

    private static void processFragmentQueue(ServerLevel level, int budget) {
        if (budget <= 0 || FRAGMENT_QUEUE.isEmpty() || level == null || !level.dimension().equals(Level.OVERWORLD)) return;
        Optional<StructureTemplate> optional = level.getServer().getStructureTemplateManager().get(TEMPLATE_ID);
        if (optional.isEmpty()) return;
        StructureTemplate template = optional.get();
        var size = template.getSize();
        if (size.getX() != TEMPLATE_WIDTH || size.getY() != TEMPLATE_HEIGHT || size.getZ() != TEMPLATE_WIDTH) return;

        Map<Integer, List<StructureTemplate.StructureBlockInfo>> fragmentBlocks = getFragmentBlockCache(template);
        OverworldSanctuarySavedData data = OverworldSanctuarySavedData.get(level.getServer());
        for (int processed = 0; processed < budget && !FRAGMENT_QUEUE.isEmpty(); processed++) {
            FragmentJob job = FRAGMENT_QUEUE.removeFirst();
            QUEUED_FRAGMENT_JOBS.remove(job);
            OverworldSanctuarySavedData.Plan plan = data.getPlan(job.x(), job.y(), job.z());
            if (plan == null || data.isFragmentGenerated(job.x(), job.y(), job.z(), job.fragmentId())) continue;

            FragmentPlacement fragment = getScatterLayout(plan).get(job.fragmentId());
            if (!isAreaLoaded(level, fragment.minX(), fragment.minZ(),
                    fragment.minX() + FRAGMENT_SIZE - 1, fragment.minZ() + FRAGMENT_SIZE - 1, plan.y())) continue;

            placeFragment(level, new BlockPos(plan.x(), plan.y(), plan.z()), fragment,
                    fragmentBlocks.getOrDefault(fragment.fragmentId(), List.of()));
            data.markFragmentGenerated(job.x(), job.y(), job.z(), job.fragmentId());
        }
    }

    private static void ensureLoadedGates(ServerLevel level, ChunkPos changedChunk) {
        OverworldSanctuarySavedData data = OverworldSanctuarySavedData.get(level.getServer());
        for (OverworldSanctuarySavedData.Location location : data.getLocations()) {
            OverworldSanctuarySavedData.Plan plan = data.getPlan(location.x(), location.y(), location.z());
            if (plan != null && !plan.generationStarted()) continue;
            BlockPos center = new BlockPos(location.x(), location.y(), location.z());
            BlockPos anchor = gateAnchor(center);
            if (PROCESSED_GATE_POSITIONS.contains(anchor.asLong())) continue;
            if (changedChunk != null && !gateIntersectsChunk(anchor, changedChunk)) continue;
            if (isGateAreaLoaded(level, anchor) && placeOathboundGate(level, center)) {
                PROCESSED_GATE_POSITIONS.add(anchor.asLong());
                break;
            }
        }
    }

    private static boolean gateIntersectsChunk(BlockPos anchor, ChunkPos chunk) {
        int chunkMinX = chunk.getMinBlockX();
        int chunkMaxX = chunkMinX + 15;
        int chunkMinZ = chunk.getMinBlockZ();
        int chunkMaxZ = chunkMinZ + 15;
        return anchor.getX() - 2 <= chunkMaxX && anchor.getX() + 2 >= chunkMinX
                && anchor.getZ() >= chunkMinZ && anchor.getZ() <= chunkMaxZ;
    }

    private static void clearTransientState() {
        CHUNK_LOAD_QUEUE.clear();
        QUEUED_CHUNK_LOADS.clear();
        PROCESSED_GATE_POSITIONS.clear();
        FRAGMENT_QUEUE.clear();
        QUEUED_FRAGMENT_JOBS.clear();
        SCATTER_LAYOUT_CACHE.clear();
        cachedFragmentTemplate = null;
        cachedFragmentBlocks = null;
    }

    private static Map<Integer, List<StructureTemplate.StructureBlockInfo>> getFragmentBlockCache(StructureTemplate template) {
        if (cachedFragmentTemplate == template && cachedFragmentBlocks != null) return cachedFragmentBlocks;

        Map<Integer, List<StructureTemplate.StructureBlockInfo>> fragments = new HashMap<>();
        StructurePlaceSettings settings = new StructurePlaceSettings();
        for (var block : BuiltInRegistries.BLOCK) {
            if (block == Blocks.AIR || block == Blocks.LANTERN) continue;
            for (StructureTemplate.StructureBlockInfo info :
                    template.filterBlocks(BlockPos.ZERO, settings, block, false)) {
                BlockPos local = info.pos();
                if (local.getY() < TEMPLATE_FLOOR_LOCAL_Y || local.getY() >= TEMPLATE_HEIGHT) continue;
                int tileX = local.getX() / FRAGMENT_SIZE;
                int tileZ = local.getZ() / FRAGMENT_SIZE;
                int fragmentId = tileZ * SOURCE_TILE_COUNT + tileX;
                fragments.computeIfAbsent(fragmentId, ignored -> new ArrayList<>()).add(info);
            }
        }
        Map<Integer, List<StructureTemplate.StructureBlockInfo>> immutable = new HashMap<>();
        fragments.forEach((id, blocks) -> immutable.put(id, List.copyOf(blocks)));
        cachedFragmentTemplate = template;
        cachedFragmentBlocks = Map.copyOf(immutable);
        return cachedFragmentBlocks;
    }

    private static List<FragmentPlacement> getScatterLayout(OverworldSanctuarySavedData.Plan plan) {
        PlanKey key = new PlanKey(plan.x(), plan.y(), plan.z(), plan.seed());
        return SCATTER_LAYOUT_CACHE.computeIfAbsent(key, ignored -> {
            List<ScatterSlot> slots = new ArrayList<>();
            for (int slotZ = 0; slotZ < SCATTER_GRID_SIZE; slotZ++) {
                for (int slotX = 0; slotX < SCATTER_GRID_SIZE; slotX++) {
                    boolean gateClearance = slotX >= 9 && slotX <= 11 && slotZ >= 9 && slotZ <= 11;
                    if (!gateClearance) slots.add(new ScatterSlot(slotX, slotZ));
                }
            }
            Collections.shuffle(slots, new Random(plan.seed()));

            BlockPos gateCenter = gateAnchor(new BlockPos(plan.x(), plan.y(), plan.z()));
            int fieldOriginX = gateCenter.getX() - SCATTER_FIELD_HALF;
            int fieldOriginZ = gateCenter.getZ() - SCATTER_FIELD_HALF;
            List<FragmentPlacement> placements = new ArrayList<>(FRAGMENT_COUNT);
            for (int fragmentId = 0; fragmentId < FRAGMENT_COUNT; fragmentId++) {
                int sourceTileX = fragmentId % SOURCE_TILE_COUNT;
                int sourceTileZ = fragmentId / SOURCE_TILE_COUNT;
                ScatterSlot slot = slots.get(fragmentId);
                placements.add(new FragmentPlacement(fragmentId, sourceTileX, sourceTileZ, slot.x(), slot.z(),
                        fieldOriginX + slot.x() * SCATTER_SLOT_SPACING,
                        fieldOriginZ + slot.z() * SCATTER_SLOT_SPACING));
            }
            return List.copyOf(placements);
        });
    }

    private static void placeFragment(ServerLevel level, BlockPos center, FragmentPlacement fragment,
                                      List<StructureTemplate.StructureBlockInfo> blocks) {
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(ArcaneVault.LOGGER)) {
            for (StructureTemplate.StructureBlockInfo info : blocks) {
                BlockPos local = info.pos();
                BlockPos target = new BlockPos(
                        fragment.minX() + local.getX() - fragment.sourceTileX() * FRAGMENT_SIZE,
                        center.getY() + local.getY() - TEMPLATE_FLOOR_LOCAL_Y,
                        fragment.minZ() + local.getZ() - fragment.sourceTileZ() * FRAGMENT_SIZE);
                if (target.getY() < level.getMinY() || target.getY() >= level.getMaxY()) continue;

                BlockState existing = level.getBlockState(target);
                if (!canPlaceFragmentBlock(existing)) continue;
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

    private static boolean canPlaceFragmentBlock(BlockState existing) {
        return existing.isAir() || existing.canBeReplaced();
    }

    private static boolean isFootprintAtLeastDistanceFromPlayers(BlockPos center, List<ServerPlayer> players) {
        BlockPos fieldCenter = gateAnchor(center);
        int minX = fieldCenter.getX() - SCATTER_FIELD_HALF;
        int maxX = minX + SCATTER_FIELD_SIZE - 1;
        int minZ = fieldCenter.getZ() - SCATTER_FIELD_HALF;
        int maxZ = minZ + SCATTER_FIELD_SIZE - 1;
        for (ServerPlayer player : players) {
            if (!player.isAlive()) continue;
            BlockPos position = player.blockPosition();
            int dx = position.getX() < minX ? minX - position.getX()
                    : position.getX() > maxX ? position.getX() - maxX : 0;
            int dz = position.getZ() < minZ ? minZ - position.getZ()
                    : position.getZ() > maxZ ? position.getZ() - maxZ : 0;
            if ((long) dx * dx + (long) dz * dz < MINIMUM_PLAYER_DISTANCE_SQUARED) return false;
        }
        return true;
    }

    private static boolean isAreaLoaded(ServerLevel level, int minX, int minZ, int maxX, int maxZ, int y) {
        if (level == null || y < level.getMinY() || y >= level.getMaxY()) return false;
        int minChunkX = minX >> 4;
        int maxChunkX = maxX >> 4;
        int minChunkZ = minZ >> 4;
        int maxChunkZ = maxZ >> 4;
        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (level.getChunkSource().getChunkNow(chunkX, chunkZ) == null) return false;
            }
        }
        return true;
    }

    private static boolean isGateAreaLoaded(ServerLevel level, BlockPos anchor) {
        return isAreaLoaded(level, anchor.getX() - 2, anchor.getZ() - 1,
                anchor.getX() + 2, anchor.getZ() + 1, anchor.getY() - 1);
    }

    private static boolean isInsideWorldBorder(ServerLevel level, BlockPos center) {
        BlockPos fieldCenter = gateAnchor(center);
        BlockPos origin = new BlockPos(fieldCenter.getX() - SCATTER_FIELD_HALF, center.getY(),
                fieldCenter.getZ() - SCATTER_FIELD_HALF);
        return level.getWorldBorder().isWithinBounds(origin)
                && level.getWorldBorder().isWithinBounds(origin.offset(SCATTER_FIELD_SIZE - 1, 0, SCATTER_FIELD_SIZE - 1));
    }

    private static BlockPos gateAnchor(BlockPos center){return center.offset(0,1,GATE_OFFSET_Z);}
    static BlockPos gateAnchorForGameTest(BlockPos center){return gateAnchor(center);}
    private static boolean placeOathboundGate(ServerLevel level, BlockPos center) {
        return placeOathboundGate(level, center, false);
    }

    private static boolean placeOathboundGate(ServerLevel level, BlockPos center, boolean bypassSiteClearance) {
        if (level == null || center == null) return false;
        BlockPos anchor = gateAnchor(center);
        if (!isGateAreaLoaded(level, anchor)) return false;
        if (!level.getBlockState(anchor).is(Blocks.CRYING_OBSIDIAN)) {
            if (!bypassSiteClearance && !isGateSiteClear(level, center)) return false;
            var brick = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
            var lamp = Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, false);
            for (int x = -2; x <= 2; x++) level.setBlock(center.offset(x, 0, GATE_OFFSET_Z), brick, 3);
            for (int y = 1; y <= 4; y++) {
                level.setBlock(center.offset(-2, y, GATE_OFFSET_Z), brick, 3);
                level.setBlock(center.offset(2, y, GATE_OFFSET_Z), brick, 3);
            }
            for (int x = -1; x <= 1; x++) level.setBlock(center.offset(x, 4, GATE_OFFSET_Z), brick, 3);
            for (int x = -2; x <= 2; x++) level.setBlock(center.offset(x, 5, GATE_OFFSET_Z), lamp, 3);
            level.setBlock(anchor, Blocks.CRYING_OBSIDIAN.defaultBlockState(), 3);
        }
        BlockState base = level.getBlockState(anchor.below());
        if (base.is(Blocks.POLISHED_BLACKSTONE_BRICKS) || base.isAir() || base.canBeReplaced()
                || isNaturalGateGround(base)) {
            level.setBlock(anchor.below(), Blocks.GOLD_BLOCK.defaultBlockState(), 3);
        }
        ensureGateSword(level, anchor);
        return true;
    }

    private static boolean isGateSiteClear(ServerLevel level, BlockPos center) {
        for (int x = -2; x <= 2; x++) {
            BlockState base = level.getBlockState(center.offset(x, 0, GATE_OFFSET_Z));
            if (!base.isAir() && !base.canBeReplaced() && !isNaturalGateGround(base)
                    && !base.is(Blocks.POLISHED_BLACKSTONE_BRICKS) && !base.is(Blocks.GOLD_BLOCK)) return false;
        }
        for (int x = -2; x <= 2; x++) {
            for (int y = 1; y <= 5; y++) {
                BlockState existing = level.getBlockState(center.offset(x, y, GATE_OFFSET_Z));
                if (!existing.isAir() && !existing.canBeReplaced()
                        && !existing.is(Blocks.POLISHED_BLACKSTONE_BRICKS)
                        && !existing.is(Blocks.REDSTONE_LAMP)
                        && !existing.is(Blocks.CRYING_OBSIDIAN)) return false;
            }
        }
        return true;
    }

    private static boolean isNaturalGateGround(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT)
                || state.is(Blocks.ROOTED_DIRT) || state.is(Blocks.PODZOL) || state.is(Blocks.MYCELIUM)
                || state.is(Blocks.STONE) || state.is(Blocks.DEEPSLATE) || state.is(Blocks.GRAVEL)
                || state.is(Blocks.SAND) || state.is(Blocks.RED_SAND) || state.is(Blocks.CLAY)
                || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.TUFF) || state.is(Blocks.ANDESITE)
                || state.is(Blocks.DIORITE) || state.is(Blocks.GRANITE) || state.is(Blocks.CALCITE)
                || state.is(Blocks.DRIPSTONE_BLOCK);
    }

    private static void ensureGateSword(ServerLevel level, BlockPos anchor) {
        AABB search = new AABB(anchor.getX() - 1, anchor.getY(), anchor.getZ() - 1,
                anchor.getX() + 2, anchor.getY() + 3, anchor.getZ() + 2);
        boolean exists = !level.getEntitiesOfClass(Display.ItemDisplay.class, search,
                entity -> entity.hasCustomName() && GATE_SWORD_NAME.equals(entity.getCustomName().getString())).isEmpty();
        if (exists) return;

        Display.ItemDisplay sword = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, level);
        sword.setPos(anchor.getX() + 0.5D, anchor.getY() + 1.0D, anchor.getZ() + 0.5D);
        sword.setItemStack(new ItemStack(Items.NETHERITE_SWORD));
        sword.setItemTransform(ItemDisplayContext.FIXED);
        sword.setNoGravity(true);
        sword.setSilent(true);
        sword.setCustomName(Component.literal(GATE_SWORD_NAME));
        sword.setCustomNameVisible(false);
        level.addFreshEntity(sword);
    }

    static boolean isGateAnchorAt(Level world,BlockPos pos){
        if(!(world instanceof ServerLevel level)||pos==null||!isGateAreaLoaded(level,pos)
                ||!level.getBlockState(pos).is(Blocks.CRYING_OBSIDIAN))return false;
        for(var loc:OverworldSanctuarySavedData.get(level.getServer()).getLocations())
            if(gateAnchor(new BlockPos(loc.x(),loc.y(),loc.z())).equals(pos))return true;
        return false;
    }
    static BlockPos findNearbyGate(ServerLevel level,ServerPlayer player){
        if(level==null||player==null)return null;BlockPos nearest=null;double best=64.0001D;
        for(var loc:OverworldSanctuarySavedData.get(level.getServer()).getLocations()){
            BlockPos anchor=gateAnchor(new BlockPos(loc.x(),loc.y(),loc.z()));
            if(!isGateAreaLoaded(level,anchor)||!level.getBlockState(anchor).is(Blocks.CRYING_OBSIDIAN))continue;
            double d=player.distanceToSqr(anchor.getX()+0.5D,anchor.getY()+0.5D,anchor.getZ()+0.5D);
            if(d<=64.0D&&d<best){nearest=anchor;best=d;}
        }return nearest;
    }
    private static BlockPos gateRune(BlockPos anchor,int index){return anchor.offset(index-2,4,0);}
    private static void resetGateRunes(ServerLevel level,BlockPos anchor){
        if (!isGateAreaLoaded(level, anchor)) return;
        for(int i=0;i<GATE_RUNE_COUNT;i++){BlockPos rune=gateRune(anchor,i);if(level.getBlockState(rune).is(Blocks.REDSTONE_LAMP))
            level.setBlock(rune,Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT,false),3);}
    }
    private static void tickGateActivations(MinecraftServer server,ServerLevel level){
        for(var entry:new ArrayList<>(GATE_ACTIVATIONS.entrySet())){
            UUID id=entry.getKey();GateActivation a=entry.getValue();ServerPlayer p=server.getPlayerList().getPlayer(id);
            if(p==null||!p.isAlive()||p.level()!=level||p.distanceToSqr(a.anchor.getX()+0.5D,a.anchor.getY()+0.5D,a.anchor.getZ()+0.5D)>64.0D||!isGateAnchorAt(level,a.anchor)){
                resetGateRunes(level,a.anchor);GATE_ACTIVATIONS.remove(id);continue;}
            long elapsed=level.getGameTime()-a.startedAt;
            while(a.litRunes<GATE_RUNE_COUNT&&elapsed>=a.litRunes){
                BlockPos rune=gateRune(a.anchor,a.litRunes);
                level.setBlock(rune,Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT,true),3);
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,rune.getX()+0.5D,rune.getY()+0.5D,rune.getZ()+0.5D,10,0.18D,0.18D,0.18D,0.015D);
                level.playSound(null,rune,SoundEvents.ANVIL_LAND,SoundSource.BLOCKS,0.35F,1.4F+a.litRunes*0.08F);a.litRunes++;}
            if(elapsed>=GATE_RUNE_COUNT){
                level.sendParticles(ParticleTypes.PORTAL,a.anchor.getX()+0.5D,a.anchor.getY()+1.5D,a.anchor.getZ()+0.5D,80,0.9D,1.3D,0.35D,0.15D);
                level.playSound(null,a.anchor,SoundEvents.WITHER_SPAWN,SoundSource.BLOCKS,0.65F,1.5F);
                OathkeeperStage3Service.requestGateConfirmation(p,a.anchor);GATE_ACTIVATIONS.remove(id);}
        }
    }

    static boolean isWithinGenerationDistanceForGameTest(BlockPos location, BlockPos player) {
        return isWithinGenerationDistance(location, player);
    }

    static boolean isLocationAllowedForGameTest(BlockPos center, BlockPos spawn,
                                                List<OverworldSanctuarySavedData.Location> existing) {
        return isLocationAllowed(center, spawn, existing);
    }

    static boolean isFootprintAtLeastDistanceFromPlayerForGameTest(BlockPos center, BlockPos player) {
        BlockPos fieldCenter = gateAnchor(center);
        int minX = fieldCenter.getX() - SCATTER_FIELD_HALF;
        int maxX = minX + SCATTER_FIELD_SIZE - 1;
        int minZ = fieldCenter.getZ() - SCATTER_FIELD_HALF;
        int maxZ = minZ + SCATTER_FIELD_SIZE - 1;
        int dx = player.getX() < minX ? minX - player.getX()
                : player.getX() > maxX ? player.getX() - maxX : 0;
        int dz = player.getZ() < minZ ? minZ - player.getZ()
                : player.getZ() > maxZ ? player.getZ() - maxZ : 0;
        return (long) dx * dx + (long) dz * dz >= MINIMUM_PLAYER_DISTANCE_SQUARED;
    }

    static BlockPos scatterSlotForGameTest(long seed, int fragmentId) {
        OverworldSanctuarySavedData.Plan plan = new OverworldSanctuarySavedData.Plan(0, 64, 0, seed, List.of());
        FragmentPlacement placement = getScatterLayout(plan).get(fragmentId);
        return new BlockPos(placement.slotX(), 0, placement.slotZ());
    }

    static BlockPos fragmentPositionForGameTest(BlockPos center, long seed, int fragmentId,
                                                int localX, int localY, int localZ) {
        OverworldSanctuarySavedData.Plan plan =
                new OverworldSanctuarySavedData.Plan(center.getX(), center.getY(), center.getZ(), seed, List.of());
        FragmentPlacement placement = getScatterLayout(plan).get(fragmentId);
        return new BlockPos(placement.minX() + localX, center.getY() + localY, placement.minZ() + localZ);
    }

    static boolean canPlaceFragmentBlockForGameTest(BlockState existing) {
        return canPlaceFragmentBlock(existing);
    }

    static boolean shouldIncludeTemplateBlockForGameTest(net.minecraft.world.level.block.Block block) {
        return block != Blocks.AIR && block != Blocks.LANTERN;
    }

    static void placeOathboundGateForGameTest(ServerLevel level, BlockPos center) {
        BlockPos anchor = gateAnchor(center);
        for (int x = anchor.getX() - 2; x <= anchor.getX() + 2; x++) {
            for (int z = anchor.getZ() - 1; z <= anchor.getZ() + 1; z++) {
                level.getChunk(x >> 4, z >> 4);
            }
        }
        if (placeOathboundGate(level, center, true)) PROCESSED_GATE_POSITIONS.add(anchor.asLong());
    }

    static boolean queueChunkLoadCandidateForGameTest(ChunkPos chunkPos) {
        int before = QUEUED_CHUNK_LOADS.size();
        enqueueChunkLoadCandidate(chunkPos);
        return QUEUED_CHUNK_LOADS.size() == before + 1;
    }

    static int queuedChunkLoadCountForGameTest() {
        return QUEUED_CHUNK_LOADS.size();
    }

    static boolean isAreaLoadedForGameTest(ServerLevel level, int minX, int minZ, int maxX, int maxZ, int y) {
        return isAreaLoaded(level, minX, minZ, maxX, maxZ, y);
    }

    private record PlanKey(int x, int y, int z, long seed) {
    }

    private record FragmentJob(int x, int y, int z, long seed, int fragmentId) {
    }

    private record ScatterSlot(int x, int z) {
    }

    private record FragmentPlacement(int fragmentId, int sourceTileX, int sourceTileZ,
                                     int slotX, int slotZ, int minX, int minZ) {
    }
}
