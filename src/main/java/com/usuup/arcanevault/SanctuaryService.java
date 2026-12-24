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
import net.minecraft.world.level.levelgen.Heightmap;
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
    private static final int NEARBY_MARKER_RADIUS = 8;
    private static final int LOCATE_SEARCH_RADIUS_CHUNKS = 1000;
    private static final int SPAWN_SAFE_RADIUS_BLOCKS = 1000;
    private static final int SPAWN_EXCLUSION_CHUNK_COUNT = 16;
    private static final int SPAWN_EXCLUSION_ANCHOR_COUNT = 143;
    private static final int SPAWN_EXCLUSION_RING_DISTANCE = 2;
    private static final int SPAWN_EXCLUSION_RING_SPREAD = 8;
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

        int safeY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                located.getX(), located.getZ());
        BlockPos teleport = new BlockPos(located.getX(), Math.max(level.getMinY() + 1, safeY), located.getZ());
        String coordinates = teleport.getX() + " " + teleport.getY() + " " + teleport.getZ();
        Component clickableCoordinates = Component.literal(coordinates).withStyle(style ->
                style.withColor(ChatFormatting.AQUA)
                        .withUnderlined(true)
                        .withClickEvent(new ClickEvent.RunCommand("/tp @s " + coordinates)));
        source.sendSuccess(() -> Component.literal("Nearest Sanctuary: ")
                .append(clickableCoordinates)
                .append(Component.literal(" (click to teleport)")), false);
        return 1;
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
        int baseY = bounds.minY();

        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                fillSupportColumn(level, new BlockPos(x, baseY, z));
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

    static boolean isSpawnExclusionPatternSafeForGameTest() {
        final int sampleRadiusChunks = (int) Math.ceil(SPAWN_SAFE_RADIUS_BLOCKS / 16.0D);
        final int gridSize = sampleRadiusChunks * 2 + 1;

        for (int phase = 0; phase < 16; phase++) {
            boolean[][] covered = new boolean[gridSize][gridSize];
            double phaseRadians = Math.PI * 2.0D * phase / 16.0D;
            int remaining = SPAWN_EXCLUSION_ANCHOR_COUNT;
            int ring = 0;
            int spread = SPAWN_EXCLUSION_RING_SPREAD;

            while (remaining > 0) {
                int anchorsInRing = Math.min(remaining, spread);
                int radius = 4 * SPAWN_EXCLUSION_RING_DISTANCE
                        + 6 * SPAWN_EXCLUSION_RING_DISTANCE * ring;
                for (int index = 0; index < anchorsInRing; index++) {
                    double angle = phaseRadians + Math.PI * 2.0D * index / spread;
                    int anchorX = (int) Math.floor(Math.cos(angle) * radius);
                    int anchorZ = (int) Math.floor(Math.sin(angle) * radius);
                    for (int dx = -SPAWN_EXCLUSION_CHUNK_COUNT; dx <= SPAWN_EXCLUSION_CHUNK_COUNT; dx++) {
                        for (int dz = -SPAWN_EXCLUSION_CHUNK_COUNT; dz <= SPAWN_EXCLUSION_CHUNK_COUNT; dz++) {
                            int x = anchorX + dx + sampleRadiusChunks;
                            int z = anchorZ + dz + sampleRadiusChunks;
                            if (x >= 0 && x < gridSize && z >= 0 && z < gridSize) {
                                covered[x][z] = true;
                            }
                        }
                    }
                }

                remaining -= anchorsInRing;
                ring++;
                spread += (2 * spread) / (ring + 1);
            }

            for (int x = -sampleRadiusChunks; x <= sampleRadiusChunks; x++) {
                for (int z = -sampleRadiusChunks; z <= sampleRadiusChunks; z++) {
                    int nearestBlockDistanceX = Math.max(0, Math.abs(x) - 1) * 16;
                    int nearestBlockDistanceZ = Math.max(0, Math.abs(z) - 1) * 16;
                    if (nearestBlockDistanceX * nearestBlockDistanceX
                            + nearestBlockDistanceZ * nearestBlockDistanceZ
                            >= SPAWN_SAFE_RADIUS_BLOCKS * SPAWN_SAFE_RADIUS_BLOCKS) {
                        continue;
                    }
                    if (!covered[x + sampleRadiusChunks][z + sampleRadiusChunks]) return false;
                }
            }
        }
        return true;
    }
}
