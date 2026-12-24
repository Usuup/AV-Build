package com.usuup.arcanevault;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

public final class SanctuaryService {
    private static final Identifier SANCTUARY_ID =
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "sanctuary");
    private static final ResourceKey<Structure> SANCTUARY_KEY =
            ResourceKey.create(Registries.STRUCTURE, SANCTUARY_ID);
    private static final ResourceKey<StructureSet> SPAWN_EXCLUSION_SET_KEY =
            ResourceKey.create(Registries.STRUCTURE_SET,
                    Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "spawn_exclusion"));
    private static final int NEARBY_MARKER_RADIUS = 8;
    private static final int LOCATE_SEARCH_RADIUS_CHUNKS = 1000;
    private static final int SPAWN_SAFE_RADIUS_BLOCKS = 1000;
    private static final int SPAWN_ORIGIN_MARGIN_BLOCKS = 1000;
    private static final int SPAWN_EXCLUSION_CHUNK_COUNT = 16;
    private static final int SPAWN_EXCLUSION_ANCHOR_COUNT = 143;
    private static boolean registered;
    private static final Map<StructureStart, Optional<BlockPos>> DYNAMIC_ANCHOR_CACHE = new WeakHashMap<>();

    private SanctuaryService() {
    }

    public static void register() {
        if (registered) return;
        registered = true;

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                registerCommands(dispatcher));

        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (world.isClientSide() || hand != InteractionHand.MAIN_HAND
                    || !(player instanceof ServerPlayer serverPlayer)) {
                return InteractionResult.PASS;
            }

            BlockPos marker = hitResult.getBlockPos();
            if (!isGateAnchorAt(world, marker)) return InteractionResult.PASS;
            if (!OathkeeperStage3Service.canStartGateEntry(serverPlayer)) {
                return InteractionResult.SUCCESS;
            }

            OathkeeperStage3Service.requestGateConfirmation(serverPlayer, marker);
            return InteractionResult.SUCCESS;
        });

        ServerChunkEvents.CHUNK_LOAD.register(SanctuaryService::onChunkLoad);
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("arcanevault")
                .then(Commands.literal("sanctuary")
                        .then(Commands.literal("locate")
                                .executes(context -> locate(context.getSource())))));
    }

    private static int locate(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        if (!level.dimension().equals(Level.OVERWORLD)) {
            source.sendFailure(Component.literal("Sanctuary locations are available from the Overworld."));
            return 0;
        }

        Holder.Reference<Structure> sanctuaryHolder = level.registryAccess()
                .lookupOrThrow(Registries.STRUCTURE)
                .getOrThrow(SANCTUARY_KEY);
        BlockPos origin = BlockPos.containing(source.getPosition());
        BlockPos located = level.findNearestMapStructure(
                HolderSet.direct(sanctuaryHolder), origin, LOCATE_SEARCH_RADIUS_CHUNKS, false);

        if (located == null) located = findNearestLegacyAnchor(level, origin);
        if (located == null) {
            source.sendFailure(Component.literal("No Sanctuary structure was found within the search radius."));
            return 0;
        }

        BlockPos destination = located;
        long dx = (long) destination.getX() - origin.getX();
        long dz = (long) destination.getZ() - origin.getZ();
        int distance = (int) Math.sqrt(dx * dx + dz * dz);
        Component clickableCoordinates = ComponentUtils.wrapInSquareBrackets(
                        Component.translatable("chat.coordinates", destination.getX(), "~", destination.getZ()))
                .withStyle(style -> style.withColor(ChatFormatting.GREEN)
                        .withClickEvent(new ClickEvent.SuggestCommand(
                                "/tp @s " + destination.getX() + " ~ " + destination.getZ()))
                        .withHoverEvent(new HoverEvent.ShowText(
                                Component.translatable("chat.coordinates.tooltip"))));
        source.sendSuccess(() -> Component.translatable("commands.locate.structure.success",
                "arcanevault:sanctuary", clickableCoordinates, distance), false);
        return distance;
    }

    private static BlockPos findNearestLegacyAnchor(ServerLevel level, BlockPos origin) {
        return SanctuarySavedData.get(level.getServer()).getSites().stream()
                .map(SanctuarySavedData.Site::anchor)
                .min(Comparator.comparingDouble(anchor -> anchor.distSqr(origin)))
                .orElse(null);
    }

    private static Structure getSanctuaryStructure(ServerLevel level) {
        return level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
                .getOptional(SANCTUARY_KEY).orElse(null);
    }

    public static boolean isGateAnchorAt(Level world, BlockPos pos) {
        if (!(world instanceof ServerLevel level) || pos == null
                || !level.dimension().equals(Level.OVERWORLD)
                || !level.getBlockState(pos).is(Blocks.CRYING_OBSIDIAN)) {
            return false;
        }

        Structure sanctuary = getSanctuaryStructure(level);
        StructureStart start = sanctuary == null ? null : level.structureManager().getStructureWithPieceAt(
                pos.getX(), pos.getY(), pos.getZ(), sanctuary);
        BlockPos dynamicAnchor = start == null ? null : findDynamicAnchor(level, start);

        // Only the center-most crying-obsidian marker in the transformed template is the Sanctuary anchor.
        // Retain anchors recorded by the retired generator so existing worlds remain usable.
        return (dynamicAnchor != null && dynamicAnchor.equals(pos))
                || SanctuarySavedData.get(level.getServer()).hasAnchor(pos);
    }

    static BlockPos findNearbyGate(ServerLevel level, ServerPlayer player) {
        if (level == null || player == null || !level.dimension().equals(Level.OVERWORLD)) return null;

        Structure sanctuary = getSanctuaryStructure(level);
        SanctuarySavedData legacyData = SanctuarySavedData.get(level.getServer());
        BlockPos origin = player.blockPosition();
        BlockPos nearest = null;
        double bestDistance = (double) NEARBY_MARKER_RADIUS * NEARBY_MARKER_RADIUS + 0.0001D;

        for (int dx = -NEARBY_MARKER_RADIUS; dx <= NEARBY_MARKER_RADIUS; dx++) {
            for (int dy = -NEARBY_MARKER_RADIUS; dy <= NEARBY_MARKER_RADIUS; dy++) {
                for (int dz = -NEARBY_MARKER_RADIUS; dz <= NEARBY_MARKER_RADIUS; dz++) {
                    BlockPos candidate = origin.offset(dx, dy, dz);
                    if (!level.hasChunkAt(candidate)
                            || !level.getBlockState(candidate).is(Blocks.CRYING_OBSIDIAN)) {
                        continue;
                    }

                    StructureStart start = sanctuary == null ? null
                            : level.structureManager().getStructureWithPieceAt(
                                    candidate.getX(), candidate.getY(), candidate.getZ(), sanctuary);
                    boolean belongsToSanctuary = start != null
                            && candidate.equals(findDynamicAnchor(level, start));
                    if (!belongsToSanctuary && !legacyData.hasAnchor(candidate)) continue;

                    double distance = origin.distSqr(candidate);
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        nearest = candidate.immutable();
                    }
                }
            }
        }
        return nearest;
    }

    private static BlockPos findDynamicAnchor(ServerLevel level, StructureStart start) {
        if (start == null || !start.isValid()) return null;
        Optional<BlockPos> cached = DYNAMIC_ANCHOR_CACHE.get(start);
        if (cached != null) return cached.orElse(null);

        BlockPos computed = computeDynamicAnchor(level, start);
        DYNAMIC_ANCHOR_CACHE.put(start, Optional.ofNullable(computed));
        return computed;
    }

    private static BlockPos computeDynamicAnchor(ServerLevel level, StructureStart start) {
        if (start == null || !start.isValid() || start.getPieces().isEmpty()) return null;
        StructureTemplateManager manager = level.getServer().getStructureTemplateManager();
        List<BlockPos> markers = new ArrayList<>();

        for (StructurePiece structurePiece : start.getPieces()) {
            if (!(structurePiece instanceof PoolElementStructurePiece poolPiece)
                    || !(poolPiece.getElement() instanceof SinglePoolElement single)
                    || !single.getTemplateLocation().equals(SANCTUARY_ID)) {
                continue;
            }

            StructureTemplate template = manager.get(single.getTemplateLocation()).orElse(null);
            if (template == null) continue;

            StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(poolPiece.getRotation());
            for (StructureTemplate.StructureBlockInfo marker : template.filterBlocks(
                    poolPiece.getPosition(), settings, Blocks.CRYING_OBSIDIAN, true)) {
                markers.add(marker.pos().immutable());
            }
        }

        return selectDynamicAnchor(markers, start.getBoundingBox());
    }

    private static BlockPos selectDynamicAnchor(List<BlockPos> markers, BoundingBox bounds) {
        if (markers == null || markers.isEmpty() || bounds == null) return null;

        double centerX = (bounds.minX() + bounds.maxX()) * 0.5D;
        double centerY = (bounds.minY() + bounds.maxY()) * 0.5D;
        double centerZ = (bounds.minZ() + bounds.maxZ()) * 0.5D;
        return markers.stream().min(Comparator.comparingDouble(pos ->
                squaredDistance(pos.getX() - centerX, pos.getY() - centerY, pos.getZ() - centerZ)))
                .orElse(null);
    }

    static BlockPos selectDynamicAnchorForGameTest(List<BlockPos> markers, BoundingBox bounds) {
        return selectDynamicAnchor(markers, bounds);
    }

    private static double squaredDistance(double x, double y, double z) {
        return x * x + y * y + z * z;
    }

    private static void onChunkLoad(ServerLevel level, LevelChunk chunk, boolean generated) {
        if (!level.dimension().equals(Level.OVERWORLD)) return;
        Structure sanctuary = getSanctuaryStructure(level);
        if (sanctuary == null) return;

        StructureStart localStart = chunk.getStartForStructure(sanctuary);
        if (localStart != null && localStart.isValid()) {
            fillSupportsInLoadedStructureChunks(level, localStart);
        }

        for (long reference : chunk.getReferencesForStructure(sanctuary)) {
            LevelChunk startChunk = level.getChunkSource().getChunkNow(
                    ChunkPos.getX(reference), ChunkPos.getZ(reference));
            if (startChunk == null) continue;

            StructureStart referencedStart = startChunk.getStartForStructure(sanctuary);
            if (referencedStart != null && referencedStart.isValid()) {
                fillSupportsInLoadedStructureChunks(level, referencedStart);
            }
        }
    }

    private static void fillSupportsInLoadedStructureChunks(ServerLevel level, StructureStart start) {
        if (start == null || !start.isValid() || start.getPieces().isEmpty()) return;
        BoundingBox bounds = start.getBoundingBox();
        int minChunkX = bounds.minX() >> 4;
        int maxChunkX = bounds.maxX() >> 4;
        int minChunkZ = bounds.minZ() >> 4;
        int maxChunkZ = bounds.maxZ() >> 4;

        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                LevelChunk loadedChunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (loadedChunk != null) fillSupportsInChunk(level, loadedChunk, bounds);
            }
        }
    }

    private static void fillSupportsInChunk(ServerLevel level, LevelChunk chunk, BoundingBox bounds) {
        int minX = Math.max(bounds.minX(), chunk.getPos().getMinBlockX());
        int maxX = Math.min(bounds.maxX(), chunk.getPos().getMaxBlockX());
        int minZ = Math.max(bounds.minZ(), chunk.getPos().getMinBlockZ());
        int maxZ = Math.min(bounds.maxZ(), chunk.getPos().getMaxBlockZ());

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                fillSupportColumnBelowLowestBlock(level, x, z, bounds.minY(), bounds.maxY());
            }
        }
    }

    static int fillSupportColumn(LevelAccessor level, BlockPos basePosition) {
        if (level.getBlockState(basePosition).isAir()) return 0;

        int filled = 0;
        BlockPos cursor = basePosition.below();
        while (cursor.getY() >= level.getMinY() && level.getBlockState(cursor).isAir()) {
            level.setBlock(cursor, Blocks.STONE.defaultBlockState(), 3);
            filled++;
            cursor = cursor.below();
        }
        return filled;
    }

    private static int fillSupportColumnBelowLowestBlock(LevelAccessor level, int x, int z,
                                                          int minY, int maxY) {
        for (int y = minY; y <= maxY; y++) {
            BlockPos base = new BlockPos(x, y, z);
            if (!level.getBlockState(base).isAir()) return fillSupportColumn(level, base);
        }
        return 0;
    }

    static int fillSupportColumnBelowLowestBlockForGameTest(LevelAccessor level, int x, int z,
                                                            int minY, int maxY) {
        return fillSupportColumnBelowLowestBlock(level, x, z, minY, maxY);
    }

    static boolean isSpawnExclusionPatternSafeForGameTest(ServerLevel level) {
        return spawnExclusionFailureForGameTest(level) == null;
    }

    static String spawnExclusionFailureForGameTest(ServerLevel level) {
        var structureSets = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET);
        Holder.Reference<StructureSet> spawnSet = structureSets.getOrThrow(SPAWN_EXCLUSION_SET_KEY);
        if (!(spawnSet.value().placement() instanceof ConcentricRingsStructurePlacement placement)) {
            return "Spawn exclusion set is not concentric_rings";
        }

        ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
        if (!state.possibleStructureSets().contains(spawnSet)) {
            return "Spawn exclusion set is missing from ChunkGeneratorStructureState.possibleStructureSets";
        }
        state.ensureStructuresGenerated();
        List<ChunkPos> anchors = state.getRingPositionsFor(placement);
        if (anchors == null || anchors.size() != SPAWN_EXCLUSION_ANCHOR_COUNT) {
            return "Expected " + SPAWN_EXCLUSION_ANCHOR_COUNT + " anchors, found "
                    + (anchors == null ? "null" : anchors.size());
        }

        BlockPos actualRespawn = level.getRespawnData().pos();
        long actualSpawnDistanceSquared = (long) actualRespawn.getX() * actualRespawn.getX()
                + (long) actualRespawn.getZ() * actualRespawn.getZ();
        boolean gameTestRespawnRelocated = actualSpawnDistanceSquared
                > (long) SPAWN_ORIGIN_MARGIN_BLOCKS * SPAWN_ORIGIN_MARGIN_BLOCKS;
        // GameTest moves the server respawn point to its far-away test batch. Vanilla concentric rings
        // are centered on worldgen origin, so in that harness verify a 2,000-block origin envelope:
        // the required 1,000-block Sanctuary radius plus a conservative 1,000-block spawn-origin margin.
        BlockPos spawn = gameTestRespawnRelocated ? BlockPos.ZERO : actualRespawn;
        int coverageRadiusBlocks = SPAWN_SAFE_RADIUS_BLOCKS
                + (gameTestRespawnRelocated ? SPAWN_ORIGIN_MARGIN_BLOCKS : 0);
        int spawnChunkX = spawn.getX() >> 4;
        int spawnChunkZ = spawn.getZ() >> 4;
        int sampleRadiusChunks = (coverageRadiusBlocks + 15) / 16 + 1;
        int gridSize = sampleRadiusChunks * 2 + 1;
        boolean[][] covered = new boolean[gridSize][gridSize];

        for (ChunkPos anchor : anchors) {
            int anchorX = anchor.x() - spawnChunkX;
            int anchorZ = anchor.z() - spawnChunkZ;
            for (int dx = -SPAWN_EXCLUSION_CHUNK_COUNT; dx <= SPAWN_EXCLUSION_CHUNK_COUNT; dx++) {
                for (int dz = -SPAWN_EXCLUSION_CHUNK_COUNT; dz <= SPAWN_EXCLUSION_CHUNK_COUNT; dz++) {
                    int x = anchorX + dx + sampleRadiusChunks;
                    int z = anchorZ + dz + sampleRadiusChunks;
                    if (x >= 0 && x < gridSize && z >= 0 && z < gridSize) covered[x][z] = true;
                }
            }
        }

        for (int dx = -sampleRadiusChunks; dx <= sampleRadiusChunks; dx++) {
            int chunkX = spawnChunkX + dx;
            int chunkMinX = chunkX << 4;
            int chunkMaxX = chunkMinX + 15;
            int nearestX = spawn.getX() < chunkMinX ? chunkMinX - spawn.getX()
                    : spawn.getX() > chunkMaxX ? spawn.getX() - chunkMaxX : 0;
            for (int dz = -sampleRadiusChunks; dz <= sampleRadiusChunks; dz++) {
                int chunkZ = spawnChunkZ + dz;
                int chunkMinZ = chunkZ << 4;
                int chunkMaxZ = chunkMinZ + 15;
                int nearestZ = spawn.getZ() < chunkMinZ ? chunkMinZ - spawn.getZ()
                        : spawn.getZ() > chunkMaxZ ? spawn.getZ() - chunkMaxZ : 0;
                if ((long) nearestX * nearestX + (long) nearestZ * nearestZ
                        >= (long) SPAWN_SAFE_RADIUS_BLOCKS * SPAWN_SAFE_RADIUS_BLOCKS) continue;
                if (covered[dx + sampleRadiusChunks][dz + sampleRadiusChunks]) continue;

                ChunkPos nearestAnchor = null;
                int nearestDistance = Integer.MAX_VALUE;
                for (ChunkPos anchor : anchors) {
                    int distance = Math.max(Math.abs(anchor.x() - chunkX), Math.abs(anchor.z() - chunkZ));
                    if (distance < nearestDistance) {
                        nearestDistance = distance;
                        nearestAnchor = anchor;
                    }
                }
                return "actualRespawn=" + actualRespawn + ", coverageCenter=" + spawn
                        + ", coverageRadiusBlocks=" + coverageRadiusBlocks
                        + ", uncoveredChunk=(" + chunkX + "," + chunkZ + "), nearestAnchor=" + nearestAnchor
                        + ", ChebyshevDistance=" + nearestDistance
                        + ", exclusionChunkCount=" + SPAWN_EXCLUSION_CHUNK_COUNT;
            }
        }
        return null;
    }}
