package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Persistent 500-block Safe Area network using a 27x9x27 owner-authored template. */
public final class DungeonSafeAreaService {
    public static final int GRID_SPACING = 500;
    public static final int GENERATION_RADIUS = 128;
    public static final int CAMPFIRE_RANGE = 6;
    public static final int RECOVERY_INTERVAL_TICKS = 200;
    public static final Identifier SAFE_AREA_TEMPLATE_ID =
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon/27x9x27/27x9x27_building_safearea1");
    private static final Map<UUID, Long> NEXT_RECOVERY_TICK = new HashMap<>();

    private DungeonSafeAreaService() { }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            ServerLevel dungeon = server.getLevel(DungeonDimensions.DUNGEON);
            if (dungeon == null) return;
            long now = dungeon.getGameTime();
            if (now % 20L == 0L) {
                enforceTrapdoors(dungeon);
                purgeMobs(dungeon);
            }
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (player.isAlive() && player.level() == dungeon) {
                    if (!DungeonService.isChecking(player) && !DungeonResetService.isResetting(dungeon)) {
                        if (player.tickCount % 20 == 0) {
                            tryGenerateNearby(dungeon, player);
                            tickCampfireRecovery(dungeon, player, now);
                        }
                    } else NEXT_RECOVERY_TICK.remove(player.getUUID());
                } else NEXT_RECOVERY_TICK.remove(player.getUUID());
            }
        });

        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (world.isClientSide() || hand != InteractionHand.MAIN_HAND
                    || !(player instanceof ServerPlayer serverPlayer)
                    || !(world instanceof ServerLevel level)
                    || !level.dimension().equals(DungeonDimensions.DUNGEON)) return InteractionResult.PASS;
            BlockPos pos = hitResult.getBlockPos();
            if (!isInsideSafeArea(level, pos)) return InteractionResult.PASS;
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.BIRCH_TRAPDOOR)) {
                closeBirchTrapdoor(level, pos, state);
                return InteractionResult.SUCCESS;
            }
            if (isExitBlock(level, pos)) {
                return DungeonService.requestReturnConfirmation(serverPlayer, pos)
                        ? InteractionResult.SUCCESS : InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });
    }

    public static void onDisconnect(ServerPlayer player) {
        if (player != null) NEXT_RECOVERY_TICK.remove(player.getUUID());
    }

    private static BlockPos gridAnchor(int gridX, int gridZ) {
        return DungeonGenerator.GRID_ORIGIN.offset(gridX * GRID_SPACING, 0, gridZ * GRID_SPACING);
    }

    private static int alignedAreaStart(int anchorCoordinate) {
        int centeredStart = anchorCoordinate - 13;
        return Math.round((centeredStart + 4) / (float) DungeonGenerator.CELL_SIZE)
                * DungeonGenerator.CELL_SIZE - 4;
    }

    /** The 500-block anchor remains fixed; the 27x27 footprint snaps to the nearest 9-block cell boundary. */
    public static BlockPos gridOrigin(int gridX, int gridZ) {
        BlockPos anchor = gridAnchor(gridX, gridZ);
        return new BlockPos(alignedAreaStart(anchor.getX()), anchor.getY(), alignedAreaStart(anchor.getZ()));
    }

    private static void tryGenerateNearby(ServerLevel level, ServerPlayer player) {
        Optional<StructureTemplate> optional = level.getServer().getStructureTemplateManager().get(SAFE_AREA_TEMPLATE_ID);
        if (optional.isEmpty()) return;
        StructureTemplate template = optional.get();
        Vec3i size = template.getSize();
        if (size.getX() != 27 || size.getY() != 9 || size.getZ() != 27) {
            ArcaneVault.LOGGER.warn("Skipping invalid UnboundDungeon Safe Area template size: {}", size);
            return;
        }
        int baseGridX = Math.round((player.blockPosition().getX() - DungeonGenerator.GRID_ORIGIN.getX()) / (float) GRID_SPACING);
        int baseGridZ = Math.round((player.blockPosition().getZ() - DungeonGenerator.GRID_ORIGIN.getZ()) / (float) GRID_SPACING);
        DungeonSafeAreaSavedData saved = DungeonSafeAreaSavedData.get(level);
        for (int gridX = baseGridX - 1; gridX <= baseGridX + 1; gridX++) {
            for (int gridZ = baseGridZ - 1; gridZ <= baseGridZ + 1; gridZ++) {
                if (gridX == 0 && gridZ == 0) continue;
                DungeonSafeAreaSavedData.AreaRecord existing = saved.getArea(gridX, gridZ);
                BlockPos origin = existing == null ? gridOrigin(gridX, gridZ)
                        : new BlockPos(existing.originX(), existing.originY(), existing.originZ());
                double dx = player.getX() - (origin.getX() + size.getX() * 0.5D);
                double dz = player.getZ() - (origin.getZ() + size.getZ() * 0.5D);
                if (dx * dx + dz * dz > (double) GENERATION_RADIUS * GENERATION_RADIUS) continue;
                if (existing != null) {
                    // Existing Safe Areas survive resets; make sure their adjacent 9x9 cells are rebuilt too.
                    DungeonGenerationQueue.enqueueSafeAreaSurroundings(level, gridX, gridZ);
                    continue;
                }
                if (!isTemplateAlignedToGrid(origin, size)) {
                    ArcaneVault.LOGGER.warn("Skipping misaligned UnboundDungeon Safe Area at {} with size {}", origin, size);
                    continue;
                }
                if (!allTemplateChunksLoaded(level, origin, size)) continue;
                StructurePlaceSettings settings = new StructurePlaceSettings().setIgnoreEntities(true);
                if (!template.placeInWorld(level, origin, origin, settings, level.getRandom(), 2)) continue;

                ArrayList<Long> trapdoors = new ArrayList<>();
                ArrayList<Long> campfires = new ArrayList<>();
                ArrayList<Long> exits = new ArrayList<>();
                ArrayList<Long> copperChests = new ArrayList<>();
                ArrayList<Long> oxidizedCopperChests = new ArrayList<>();
                scanPlacedArea(level, origin, size, trapdoors, campfires, exits, copperChests, oxidizedCopperChests);
                DungeonSafeAreaSavedData.AreaRecord record = new DungeonSafeAreaSavedData.AreaRecord(
                        origin.getX(), origin.getY(), origin.getZ(), size.getX(), size.getY(), size.getZ(),
                        trapdoors, campfires, exits, copperChests, oxidizedCopperChests);
                if (saved.addArea(gridX, gridZ, record)) {
                    stampProtectedCells(level, origin, size);
                    DungeonGenerationQueue.enqueueSafeAreaSurroundings(level, gridX, gridZ);
                    ArcaneVault.LOGGER.info("Generated persistent UnboundDungeon Safe Area at grid ({}, {}). "
                            + "Trapdoors={}, campfires={}, exits={}, copper chests={}, oxidized chests={}",
                            gridX, gridZ, trapdoors.size(), campfires.size(), exits.size(),
                            copperChests.size(), oxidizedCopperChests.size());
                }
            }
        }
    }

    private static boolean isTemplateAlignedToGrid(BlockPos origin, Vec3i size) {
        return origin != null && size != null && origin.getY() == DungeonGenerator.GRID_ORIGIN.getY()
                && size.getX() == 27 && size.getY() == 9 && size.getZ() == 27
                && Math.floorMod(origin.getX() - DungeonGenerator.GRID_ORIGIN.getX() + 4, DungeonGenerator.CELL_SIZE) == 0
                && Math.floorMod(origin.getZ() - DungeonGenerator.GRID_ORIGIN.getZ() + 4, DungeonGenerator.CELL_SIZE) == 0;
    }

    static boolean isTemplateAlignedToGridForGameTest(BlockPos origin, Vec3i size) {
        return isTemplateAlignedToGrid(origin, size);
    }

    private static boolean allTemplateChunksLoaded(ServerLevel level, BlockPos origin, Vec3i size) {
        int minChunkX = Math.floorDiv(origin.getX(), 16);
        int maxChunkX = Math.floorDiv(origin.getX() + size.getX() - 1, 16);
        int minChunkZ = Math.floorDiv(origin.getZ(), 16);
        int maxChunkZ = Math.floorDiv(origin.getZ() + size.getZ() - 1, 16);
        for (int x = minChunkX; x <= maxChunkX; x++) for (int z = minChunkZ; z <= maxChunkZ; z++)
            if (!level.hasChunkAt(new BlockPos(x * 16, origin.getY(), z * 16))) return false;
        return true;
    }

    private static void scanPlacedArea(ServerLevel level, BlockPos origin, Vec3i size,
                                       List<Long> trapdoors, List<Long> campfires, List<Long> exits,
                                       List<Long> copperChests, List<Long> oxidizedCopperChests) {
        for (int x = 0; x < size.getX(); x++) for (int y = 0; y < size.getY(); y++) for (int z = 0; z < size.getZ(); z++) {
            BlockPos pos = origin.offset(x, y, z);
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.BIRCH_TRAPDOOR)) {
                trapdoors.add(pos.asLong());
                closeBirchTrapdoor(level, pos, state);
            }
            if (state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)) campfires.add(pos.asLong());
            if (state.is(Blocks.CRYING_OBSIDIAN)) exits.add(pos.asLong());
            String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
            if (path.equals("waxed_copper_chest")) copperChests.add(pos.asLong());
            else if (path.equals("waxed_oxidized_copper_chest")) oxidizedCopperChests.add(pos.asLong());
        }
    }

    private static void stampProtectedCells(ServerLevel level, BlockPos origin, Vec3i size) {
        DungeonSavedData saved = DungeonSavedData.get(level);
        int minX = Math.floorDiv(origin.getX() - DungeonGenerator.GRID_ORIGIN.getX() + 4, DungeonGenerator.CELL_SIZE);
        int maxX = Math.floorDiv(origin.getX() + size.getX() - 1 - DungeonGenerator.GRID_ORIGIN.getX() + 4, DungeonGenerator.CELL_SIZE);
        int minZ = Math.floorDiv(origin.getZ() - DungeonGenerator.GRID_ORIGIN.getZ() + 4, DungeonGenerator.CELL_SIZE);
        int maxZ = Math.floorDiv(origin.getZ() + size.getZ() - 1 - DungeonGenerator.GRID_ORIGIN.getZ() + 4, DungeonGenerator.CELL_SIZE);
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++)
            saved.stampCell(x, z);
    }

    private static void closeBirchTrapdoor(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.is(Blocks.BIRCH_TRAPDOOR) && state.getValue(TrapDoorBlock.OPEN))
            level.setBlock(pos, state.setValue(TrapDoorBlock.OPEN, false), 3);
    }

    private static void enforceTrapdoors(ServerLevel level) {
        for (DungeonSafeAreaSavedData.AreaRecord area : DungeonSafeAreaSavedData.get(level).getAreas()) {
            for (long packed : area.trapdoors()) {
                BlockPos pos = BlockPos.of(packed);
                if (level.hasChunkAt(pos)) closeBirchTrapdoor(level, pos, level.getBlockState(pos));
            }
        }
    }

    private static void purgeMobs(ServerLevel level) {
        for (DungeonSafeAreaSavedData.AreaRecord area : DungeonSafeAreaSavedData.get(level).getAreas()) {
            for (Mob mob : level.getEntitiesOfClass(Mob.class, area.bounds(),
                    candidate -> area.contains(candidate.blockPosition()))) mob.discard();
        }
    }

    /** Tracks special blocks players place after a Safe Area has been generated. */
    public static void onPlayerBlockPlaced(ServerLevel level, BlockPos pos, BlockState state) {
        if (level == null || pos == null || state == null || !isInsideSafeArea(level, pos)) return;
        DungeonSafeAreaSavedData saved = DungeonSafeAreaSavedData.get(level);
        if (state.is(Blocks.BIRCH_TRAPDOOR)) {
            closeBirchTrapdoor(level, pos, state);
            saved.addTrapdoor(pos);
        }
        if (state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)) saved.addCampfire(pos);
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (path.equals("waxed_copper_chest")) saved.addCopperChest(pos, false);
        else if (path.equals("waxed_oxidized_copper_chest")) saved.addCopperChest(pos, true);
    }

    public static boolean isInsideSafeArea(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel) || pos == null) return false;
        int gridX = Math.round((pos.getX() - DungeonGenerator.GRID_ORIGIN.getX()) / (float) GRID_SPACING);
        int gridZ = Math.round((pos.getZ() - DungeonGenerator.GRID_ORIGIN.getZ()) / (float) GRID_SPACING);
        DungeonSafeAreaSavedData.AreaRecord area = DungeonSafeAreaSavedData.get(serverLevel).getArea(gridX, gridZ);
        return area != null && area.contains(pos);
    }

    public static boolean isInsideSafeArea(ServerLevel level, BlockPos pos) {
        return isInsideSafeArea((Level) level, pos);
    }

    public static boolean isExitBlock(ServerLevel level, BlockPos pos) {
        if (level == null || pos == null || !level.getBlockState(pos).is(Blocks.CRYING_OBSIDIAN)) return false;
        int gridX = Math.round((pos.getX() - DungeonGenerator.GRID_ORIGIN.getX()) / (float) GRID_SPACING);
        int gridZ = Math.round((pos.getZ() - DungeonGenerator.GRID_ORIGIN.getZ()) / (float) GRID_SPACING);
        DungeonSafeAreaSavedData.AreaRecord area = DungeonSafeAreaSavedData.get(level).getArea(gridX, gridZ);
        return area != null && area.contains(pos) && area.hasExit(pos);
    }

    public static boolean isGridCellProtected(ServerLevel level, int cellX, int cellZ) {
        if (level == null) return false;
        BlockPos origin = DungeonGenerator.cellOrigin(DungeonGenerator.GRID_ORIGIN, cellX, cellZ);
        return DungeonSafeAreaSavedData.get(level).getAreas().stream()
                .anyMatch(area -> area.intersectsXZ(origin.getX(), origin.getZ(),
                        origin.getX() + DungeonGenerator.CELL_SIZE, origin.getZ() + DungeonGenerator.CELL_SIZE));
    }

    public static boolean intersectsGroup(ServerLevel level, int anchorX, int anchorZ) {
        if (level == null) return false;
        BlockPos origin = DungeonGenerator.cellOrigin(DungeonGenerator.GRID_ORIGIN, anchorX, anchorZ);
        int width = DungeonGenerator.CELL_SIZE * 2;
        return DungeonSafeAreaSavedData.get(level).getAreas().stream()
                .anyMatch(area -> area.intersectsXZ(origin.getX(), origin.getZ(), origin.getX() + width, origin.getZ() + width));
    }

    private static boolean nearCampfire(ServerLevel level, ServerPlayer player) {
        for (DungeonSafeAreaSavedData.AreaRecord area : DungeonSafeAreaSavedData.get(level).getAreas()) {
            for (long packed : area.campfires()) {
                BlockPos pos = BlockPos.of(packed);
                if (!level.hasChunkAt(pos)) continue;
                BlockState state = level.getBlockState(pos);
                if (!(state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE))) continue;
                if (player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D)
                        <= (double) CAMPFIRE_RANGE * CAMPFIRE_RANGE) return true;
            }
        }
        return false;
    }

    private static void tickCampfireRecovery(ServerLevel level, ServerPlayer player, long now) {
        UUID id = player.getUUID();
        if (!isInsideSafeArea(level, player.blockPosition()) || !nearCampfire(level, player)) {
            NEXT_RECOVERY_TICK.remove(id);
            return;
        }
        Long next = NEXT_RECOVERY_TICK.get(id);
        if (next == null) {
            NEXT_RECOVERY_TICK.put(id, now + RECOVERY_INTERVAL_TICKS);
            return;
        }
        if (now < next) return;
        float oldHealth = player.getHealth();
        var food = player.getFoodData();
        int oldFood = food.getFoodLevel();
        float oldSaturation = food.getSaturationLevel();
        player.heal(2.0F);
        int foodLevel = Math.min(20, oldFood + 2);
        food.setFoodLevel(foodLevel);
        food.setSaturation(Math.min((float) foodLevel, oldSaturation + 2.0F));
        float healthGained = player.getHealth() - oldHealth;
        int foodGained = food.getFoodLevel() - oldFood;
        float saturationGained = food.getSaturationLevel() - oldSaturation;
        String feedback = healthGained > 0.0F || foodGained > 0 || saturationGained > 0.0F
                ? "Campfire recovery: +" + (int) healthGained + " HP, +" + foodGained
                        + " hunger, +" + (int) saturationGained + " saturation."
                : "Campfire warmth pulses around you. Your health and hunger are already full.";
        player.sendSystemMessage(Component.literal(feedback), true);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 0.8D, player.getZ(),
                4, 0.25D, 0.35D, 0.25D, 0.0D);
        NEXT_RECOVERY_TICK.put(id, now + RECOVERY_INTERVAL_TICKS);
    }

    static void enforceTrapdoorsForGameTest(ServerLevel level) { enforceTrapdoors(level); }
    static void tickCampfireRecoveryForGameTest(ServerPlayer player, long now) {
        if (player != null && player.level() instanceof ServerLevel level) tickCampfireRecovery(level, player, now);
    }
    static void recordAreaForGameTest(ServerLevel level, int gridX, int gridZ, BlockPos origin, Vec3i size,
                                      List<BlockPos> trapdoors, List<BlockPos> campfires, List<BlockPos> exits) {
        if (level == null || origin == null || size == null) return;
        List<Long> traps = trapdoors == null ? List.of() : trapdoors.stream().map(BlockPos::asLong).toList();
        List<Long> fires = campfires == null ? List.of() : campfires.stream().map(BlockPos::asLong).toList();
        List<Long> exitBlocks = exits == null ? List.of() : exits.stream().map(BlockPos::asLong).toList();
        DungeonSafeAreaSavedData.get(level).replaceAreaForGameTest(gridX, gridZ,
                new DungeonSafeAreaSavedData.AreaRecord(origin.getX(), origin.getY(), origin.getZ(),
                        size.getX(), size.getY(), size.getZ(), traps, fires, exitBlocks, List.of(), List.of()));
    }
    static BlockPos gridOriginForGameTest(int gridX, int gridZ) { return gridOrigin(gridX, gridZ); }
    static BlockPos gridAnchorForGameTest(int gridX, int gridZ) { return gridAnchor(gridX, gridZ); }
    static int gridSpacingForGameTest() { return GRID_SPACING; }
}