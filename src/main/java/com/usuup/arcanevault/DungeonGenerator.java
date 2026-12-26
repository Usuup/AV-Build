package com.usuup.arcanevault;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Deterministic unbounded 9-block Dungeon grid. All world mutation is tick-budgeted by GroupBuilder. */
public final class DungeonGenerator {
    public static final int CELL_SIZE = 9;
    public static final int ROOM_HEIGHT = 9;
    public static final int LARGE_SIZE = 18;
    public static final float LARGE_ROOM_CHANCE = 0.08F;
    public static final BlockPos GRID_ORIGIN = new BlockPos(0, 63, 0);
    private static final long GRID_SALT = 0x415243414E45564CL;
    private static final int NORTH = 1, EAST = 2, SOUTH = 4, WEST = 8;
    private static final int CLEAR_BLOCKS_PER_STEP = 1024;
    private static final int PLACE_BLOCKS_PER_STEP = 512;
    private static final int LOOT_POSITIONS_PER_STEP = 1024;
    private static final int ENTITY_DISCARDS_PER_STEP = 64;
    private static final int BLOCK_TYPES_SCANNED_PER_STEP = 256;
    public static final int DOOR_HEIGHT = 2;
    private static final List<Block> BLOCK_TYPES = BuiltInRegistries.BLOCK.stream().toList();

    private record RoomOption(String path, int weight) { }
    private static final List<RoomOption> SMALL_ROOMS = List.of(
            new RoomOption("normal_room", 30), new RoomOption("arch_room", 12),
            new RoomOption("house_room", 8), new RoomOption("ladder_room1", 4),
            new RoomOption("ladder_room2", 4), new RoomOption("ladder_room3", 4),
            new RoomOption("ladder_room4", 4), new RoomOption("pillar_room", 8),
            new RoomOption("supply_room1", 5), new RoomOption("supply_room2", 5),
            new RoomOption("supply_room3", 5), new RoomOption("tree_room", 5),
            new RoomOption("well_room", 6)
    );
    private static final List<RoomOption> LARGE_ROOMS = List.of(
            new RoomOption("execution_room", 2), new RoomOption("market_room", 3),
            new RoomOption("meeting_room", 5)
    );

    private DungeonGenerator() { }

    public static boolean allChunksLoaded(ServerLevel level, int anchorX, int anchorZ) {
        BlockPos origin = cellOrigin(GRID_ORIGIN, anchorX, anchorZ);
        int maxX = origin.getX() + LARGE_SIZE - 1;
        int maxZ = origin.getZ() + LARGE_SIZE - 1;
        for (int cx = Math.floorDiv(origin.getX(), 16); cx <= Math.floorDiv(maxX, 16); cx++) {
            for (int cz = Math.floorDiv(origin.getZ(), 16); cz <= Math.floorDiv(maxZ, 16); cz++) {
                if (!level.getChunkSource().hasChunk(cx, cz)) return false;
            }
        }
        return true;
    }

    public static GroupBuilder createGroupBuilder(ServerLevel level, int anchorX, int anchorZ, long sessionId) {
        return new GroupBuilder(level, anchorX, anchorZ, sessionId);
    }

    public static final class GroupBuilder {
        private enum Phase { CLEAR_ENTITIES, CLEAR_BLOCKS, SELECT, SCAN_TEMPLATE, PLACE_TEMPLATE, DOORS, LOOT, FINALIZE, DONE, ABORTED }
        private static final class TemplatePlan {
            final StructureTemplate template;
            final BlockPos origin;
            final List<StructureTemplate.StructureBlockInfo> blocks = new ArrayList<>();
            final Map<BlockPos, BlockState> sealedStates = new HashMap<>();
            int blockTypeIndex;
            int placeIndex;
            TemplatePlan(StructureTemplate template, BlockPos origin) { this.template = template; this.origin = origin; }
        }

        private final ServerLevel level;
        private final int anchorX;
        private final int anchorZ;
        private final long sessionId;
        private final BlockPos origin;
        private final long seed;
        private final RandomSource random;
        private final List<Entity> entities;
        private final List<TemplatePlan> plans = new ArrayList<>();
        private final List<BlockPos> doors = new ArrayList<>();
        private final List<Holder.Reference<Enchantment>> eligibleEnchantments;
        private Phase phase = Phase.CLEAR_ENTITIES;
        private int entityIndex;
        private int blockIndex;
        private int planIndex;
        private int doorIndex;
        private int lootIndex;
        private boolean large;

        private GroupBuilder(ServerLevel level, int anchorX, int anchorZ, long sessionId) {
            this.level = level;
            this.anchorX = anchorX;
            this.anchorZ = anchorZ;
            this.sessionId = sessionId;
            this.origin = cellOrigin(GRID_ORIGIN, anchorX, anchorZ);
            this.seed = mix64(DungeonSavedData.get(level).sessionSeed() ^ GRID_SALT
                    ^ ((long) anchorX * 0x9E3779B97F4A7C15L)
                    ^ ((long) anchorZ * 0xC2B2AE3D27D4EB4FL));
            this.random = RandomSource.create(seed);
            BlockPos max = origin.offset(LARGE_SIZE - 1, ROOM_HEIGHT - 1, LARGE_SIZE - 1);
            this.entities = new ArrayList<>(level.getEntities((Entity) null,
                    new AABB(origin.getX(), origin.getY(), origin.getZ(),
                            max.getX() + 1.0D, max.getY() + 1.0D, max.getZ() + 1.0D),
                    entity -> !(entity instanceof Player)));
            this.eligibleEnchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                    .listElements().filter(holder -> holder.unwrapKey().map(key -> {
                        String namespace = key.identifier().getNamespace();
                        return namespace.equals("minecraft") || namespace.equals(ArcaneVault.MOD_ID);
                    }).orElse(false)).toList();
        }

        /** Advances at most one bounded phase step. Returns true only after all four stamps are committed. */
        public boolean step() {
            if (phase == Phase.DONE) return true;
            if (phase == Phase.ABORTED) return false;
            switch (phase) {
                case CLEAR_ENTITIES -> {
                    int end = Math.min(entities.size(), entityIndex + ENTITY_DISCARDS_PER_STEP);
                    while (entityIndex < end) entities.get(entityIndex++).discard();
                    if (entityIndex >= entities.size()) phase = Phase.CLEAR_BLOCKS;
                }
                case CLEAR_BLOCKS -> {
                    int end = Math.min(LARGE_SIZE * LARGE_SIZE * ROOM_HEIGHT, blockIndex + CLEAR_BLOCKS_PER_STEP);
                    while (blockIndex < end) {
                        BlockPos pos = positionAt(origin, blockIndex++);
                        if (DungeonSavedData.get(level).isSpawnRoomInitialized() && isStaticSpawnRoomPosition(pos)) continue;
                        BlockEntity be = level.getBlockEntity(pos);
                        if (be instanceof Container container) container.clearContent();
                        if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    }
                    if (blockIndex >= LARGE_SIZE * LARGE_SIZE * ROOM_HEIGHT) phase = Phase.SELECT;
                }
                case SELECT -> selectTemplates();
                case SCAN_TEMPLATE -> scanTemplateBlocks();
                case PLACE_TEMPLATE -> placeTemplateBlocks();
                case DOORS -> processDoors();
                case LOOT -> populateLoot();
                case FINALIZE -> {
                    DungeonSavedData state = DungeonSavedData.get(level);
                    // The owning queue validates its sessionId before every step and discards stale builders.
                    for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) state.stampCell(anchorX + dx, anchorZ + dz);
                    if (containsArrival(anchorX, anchorZ)) state.markSpawnRoomInitialized();
                    phase = Phase.DONE;
                    return true;
                }
                default -> { }
            }
            return phase == Phase.DONE;
        }

        public boolean isAborted() { return phase == Phase.ABORTED; }
        public String phaseName() { return phase.name(); }

        private void selectTemplates() {
            StructureTemplateManager manager = level.getServer().getStructureTemplateManager();
            large = !containsArrival(anchorX, anchorZ) && random.nextFloat() < LARGE_ROOM_CHANCE;
            if (large) {
                addPlan(manager, roomId("18x9x18", chooseRoom(LARGE_ROOMS, random)), origin, LARGE_SIZE);
            } else {
                for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) {
                    int x = anchorX + dx, z = anchorZ + dz;
                    long cellSeed = mix64(DungeonSavedData.get(level).sessionSeed() ^ GRID_SALT
                            ^ ((long) x * 0x9E3779B97F4A7C15L)
                            ^ ((long) z * 0xC2B2AE3D27D4EB4FL));
                    RandomSource cellRandom = RandomSource.create(cellSeed);
                    if (x == 0 && z == 0 && DungeonSavedData.get(level).isSpawnRoomInitialized()) continue;
                    String room = x == 0 && z == 0 ? "normal_room" : chooseRoom(SMALL_ROOMS, cellRandom);
                    addPlan(manager, roomId("9x9x9", room), cellOrigin(GRID_ORIGIN, x, z), CELL_SIZE);
                }
            }
            int expectedPlans = large ? 1 : 4 - (DungeonSavedData.get(level).isSpawnRoomInitialized() && containsArrival(anchorX, anchorZ) ? 1 : 0);
            if (plans.size() != expectedPlans) { phase = Phase.ABORTED; return; }
            planIndex = 0;
            phase = Phase.SCAN_TEMPLATE;
        }

        private void addPlan(StructureTemplateManager manager, Identifier id, BlockPos at, int expectedWidth) {
            Optional<StructureTemplate> optional = manager.get(id);
            if (optional.isEmpty()) {
                ArcaneVault.LOGGER.warn("Dungeon room template {} is missing.", id);
                return;
            }
            StructureTemplate template = optional.get();
            var size = template.getSize();
            if (size.getX() != expectedWidth || size.getY() != ROOM_HEIGHT || size.getZ() != expectedWidth) {
                ArcaneVault.LOGGER.warn("Ignoring Dungeon room {} with unexpected size {}.", id, size);
                return;
            }
            plans.add(new TemplatePlan(template, at));
        }

        private void scanTemplateBlocks() {
            TemplatePlan plan = plans.get(planIndex);
            StructurePlaceSettings settings = new StructurePlaceSettings();
            int end = Math.min(BLOCK_TYPES.size(), plan.blockTypeIndex + BLOCK_TYPES_SCANNED_PER_STEP);
            while (plan.blockTypeIndex < end) {
                Block block = BLOCK_TYPES.get(plan.blockTypeIndex++);
                plan.blocks.addAll(plan.template.filterBlocks(plan.origin, settings, block));
            }
            if (plan.blockTypeIndex >= BLOCK_TYPES.size()) {
                plan.blocks.sort(Comparator.comparing(info -> info.state().hasBlockEntity()));
                sealTemplateOpenings(plan);
                phase = Phase.PLACE_TEMPLATE;
            }
        }

        private void placeTemplateBlocks() {
            TemplatePlan plan = plans.get(planIndex);
            int end = Math.min(plan.blocks.size(), plan.placeIndex + PLACE_BLOCKS_PER_STEP);
            while (plan.placeIndex < end) {
                StructureTemplate.StructureBlockInfo info = plan.blocks.get(plan.placeIndex++);
                BlockPos pos = info.pos();
                BlockState placedState = plan.sealedStates.getOrDefault(pos, info.state());
                if (!level.getBlockState(pos).equals(placedState)) level.setBlock(pos, placedState, 3);
                CompoundTag nbt = info.nbt();
                if (nbt != null && !placedState.isAir()) {
                    BlockEntity blockEntity = BlockEntity.loadStatic(pos, placedState, nbt, level.registryAccess());
                    if (blockEntity != null) {
                        LevelChunk chunk = level.getChunkAt(pos);
                        chunk.setBlockEntity(blockEntity);
                        blockEntity.setChanged();
                    }
                }
            }
            if (plan.placeIndex >= plan.blocks.size()) {
                planIndex++;
                if (planIndex < plans.size()) phase = Phase.SCAN_TEMPLATE;
                else {
                    buildDoorList();
                    phase = Phase.DOORS;
                }
            }
        }

        private static void sealTemplateOpenings(TemplatePlan plan) {
            int width = plan.template.getSize().getX(), depth = plan.template.getSize().getZ();
            Map<BlockPos, BlockState> states = new HashMap<>();
            for (StructureTemplate.StructureBlockInfo info : plan.blocks) states.put(info.pos(), info.state());
            for (int y = 1; y <= 3; y++) {
                sealEdgeRow(plan, states, y, true, false, width, depth);
                sealEdgeRow(plan, states, y, true, true, width, depth);
                sealEdgeRow(plan, states, y, false, false, width, depth);
                sealEdgeRow(plan, states, y, false, true, width, depth);
            }
        }
        private static void sealEdgeRow(TemplatePlan plan, Map<BlockPos, BlockState> states, int y,
                                        boolean horizontal, boolean farSide, int width, int depth) {
            int length = horizontal ? width : depth;
            List<BlockPos> positions = new ArrayList<>(length);
            List<Integer> solidIndices = new ArrayList<>();
            for (int i = 0; i < length; i++) {
                BlockPos pos = horizontal
                        ? new BlockPos(plan.origin.getX() + i, plan.origin.getY() + y, plan.origin.getZ() + (farSide ? depth - 1 : 0))
                        : new BlockPos(plan.origin.getX() + (farSide ? width - 1 : 0), plan.origin.getY() + y, plan.origin.getZ() + i);
                positions.add(pos);
                BlockState state = states.get(pos);
                if (state != null && !state.isAir()) solidIndices.add(i);
            }
            if (solidIndices.isEmpty()) return;
            for (int i = 0; i < positions.size(); i++) {
                BlockPos pos = positions.get(i);
                BlockState current = states.get(pos);
                if (current == null || !current.isAir()) continue;
                int nearest = solidIndices.get(0);
                for (int candidate : solidIndices) if (Math.abs(candidate - i) < Math.abs(nearest - i)) nearest = candidate;
                plan.sealedStates.put(pos, states.get(positions.get(nearest)));
            }
        }

        private void buildDoorList() {
            doors.clear();
            if (large) {
                for (int dx = 0; dx < 2; dx++) {
                    int x = anchorX + dx;
                    BlockPos cell = cellOrigin(GRID_ORIGIN, x, anchorZ);
                    if (edgeOpen(DungeonSavedData.get(level).sessionSeed(), x, anchorZ, 0))
                        addDoor(doors, cell.getX() + 4, cell.getY(), cell.getZ());
                    cell = cellOrigin(GRID_ORIGIN, x, anchorZ + 1);
                    if (edgeOpen(DungeonSavedData.get(level).sessionSeed(), x, anchorZ + 2, 0))
                        addDoor(doors, cell.getX() + 4, cell.getY(), cell.getZ() + 8);
                }
                for (int dz = 0; dz < 2; dz++) {
                    int z = anchorZ + dz;
                    BlockPos cell = cellOrigin(GRID_ORIGIN, anchorX + 1, z);
                    if (edgeOpen(DungeonSavedData.get(level).sessionSeed(), anchorX + 2, z, 1))
                        addDoor(doors, cell.getX() + 8, cell.getY(), cell.getZ() + 4);
                    cell = cellOrigin(GRID_ORIGIN, anchorX, z);
                    if (edgeOpen(DungeonSavedData.get(level).sessionSeed(), anchorX, z, 1))
                        addDoor(doors, cell.getX(), cell.getY(), cell.getZ() + 4);
                }
            } else {
                for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) {
                    int x = anchorX + dx, z = anchorZ + dz;
                    BlockPos cell = cellOrigin(GRID_ORIGIN, x, z);
                    if (edgeOpen(DungeonSavedData.get(level).sessionSeed(), x, z, 0))
                        addDoor(doors, cell.getX() + 4, cell.getY(), cell.getZ());
                    if (edgeOpen(DungeonSavedData.get(level).sessionSeed(), x + 1, z, 1))
                        addDoor(doors, cell.getX() + 8, cell.getY(), cell.getZ() + 4);
                    if (edgeOpen(DungeonSavedData.get(level).sessionSeed(), x, z + 1, 0))
                        addDoor(doors, cell.getX() + 4, cell.getY(), cell.getZ() + 8);
                    if (edgeOpen(DungeonSavedData.get(level).sessionSeed(), x, z, 1))
                        addDoor(doors, cell.getX(), cell.getY(), cell.getZ() + 4);
                }
            }
        }

        private void processDoors() {
            int end = Math.min(doors.size(), doorIndex + PLACE_BLOCKS_PER_STEP);
            while (doorIndex < end) {
                BlockPos base = doors.get(doorIndex++);
                for (int y = 1; y <= DOOR_HEIGHT; y++) level.setBlock(base.above(y), Blocks.AIR.defaultBlockState(), 3);
            }
            if (doorIndex >= doors.size()) phase = Phase.LOOT;
        }

        private void populateLoot() {
            int end = Math.min(LARGE_SIZE * LARGE_SIZE * ROOM_HEIGHT, lootIndex + LOOT_POSITIONS_PER_STEP);
            while (lootIndex < end) {
                BlockPos pos = positionAt(origin, lootIndex++);
                BlockEntity be = level.getBlockEntity(pos);
                if (be instanceof Container container) fillContainer(level, container, random, eligibleEnchantments);
            }
            if (lootIndex >= LARGE_SIZE * LARGE_SIZE * ROOM_HEIGHT) phase = Phase.FINALIZE;
        }
    }

    private static void addDoor(List<BlockPos> doors, int x, int y, int z) {
        BlockPos base = new BlockPos(x, y, z);
        if (!doors.contains(base)) doors.add(base);
    }

    private static BlockPos positionAt(BlockPos origin, int index) {
        int x = index % LARGE_SIZE;
        int z = (index / LARGE_SIZE) % LARGE_SIZE;
        int y = index / (LARGE_SIZE * LARGE_SIZE);
        return origin.offset(x, y, z);
    }

    private static boolean containsArrival(int anchorX, int anchorZ) {
        return anchorX <= 0 && anchorX + 1 >= 0 && anchorZ <= 0 && anchorZ + 1 >= 0;
    }

    private static BlockPos cellOrigin(BlockPos centerFloor, int cellX, int cellZ) {
        return centerFloor.offset(cellX * CELL_SIZE - 4, 0, cellZ * CELL_SIZE - 4);
    }
    public static boolean isStaticSpawnRoomPosition(BlockPos pos) {
        return pos.getY() >= GRID_ORIGIN.getY() && pos.getY() < GRID_ORIGIN.getY() + ROOM_HEIGHT
                && pos.getX() >= -4 && pos.getX() <= 4 && pos.getZ() >= -4 && pos.getZ() <= 4;
    }
    /** Places the permanent normal room once; later session resets never clear or randomize it. */
    public static boolean ensureStaticSpawnRoom(ServerLevel level) {
        DungeonSavedData saved = DungeonSavedData.get(level);
        if (saved.isSpawnRoomInitialized()) return true;
        StructureTemplate template = level.getServer().getStructureTemplateManager().get(roomId("9x9x9", "normal_room")).orElse(null);
        if (template == null || template.getSize().getX() != CELL_SIZE || template.getSize().getY() != ROOM_HEIGHT
                || template.getSize().getZ() != CELL_SIZE) return false;
        GroupBuilder.TemplatePlan plan = new GroupBuilder.TemplatePlan(template, cellOrigin(GRID_ORIGIN, 0, 0));
        StructurePlaceSettings settings = new StructurePlaceSettings();
        for (Block block : BLOCK_TYPES) plan.blocks.addAll(template.filterBlocks(plan.origin, settings, block));
        plan.blocks.sort(Comparator.comparing(info -> info.state().hasBlockEntity()));
        GroupBuilder.sealTemplateOpenings(plan);
        for (StructureTemplate.StructureBlockInfo info : plan.blocks) {
            BlockPos pos = info.pos();
            BlockState placedState = plan.sealedStates.getOrDefault(pos, info.state());
            level.setBlock(pos, placedState, 3);
            CompoundTag nbt = info.nbt();
            if (nbt != null && !placedState.isAir()) {
                BlockEntity blockEntity = BlockEntity.loadStatic(pos, placedState, nbt, level.registryAccess());
                if (blockEntity != null) { LevelChunk chunk = level.getChunkAt(pos); chunk.setBlockEntity(blockEntity); blockEntity.setChanged(); }
            }
        }
        BlockPos eastDoor = cellOrigin(GRID_ORIGIN, 0, 0).offset(8, 0, 4);
        for (int y = 1; y <= DOOR_HEIGHT; y++) level.setBlock(eastDoor.above(y), Blocks.AIR.defaultBlockState(), 3);
        saved.markSpawnRoomInitialized();
        return true;
    }

    public static boolean edgeOpen(long seed, int edgeX, int edgeZ, int axis) {
        if (edgeX == 1 && edgeZ == 0 && axis == 1) return true;
        long edgeSeed = mix64(seed ^ GRID_SALT ^ ((long) edgeX * 0x9E3779B97F4A7C15L)
                ^ ((long) edgeZ * 0xC2B2AE3D27D4EB4FL)
                ^ (axis == 0 ? 0x165667B19E3779F9L : 0x85EBCA77C2B2AE63L));
        return RandomSource.create(edgeSeed).nextBoolean();
    }

    public static int edgeMask(long seed, int cellX, int cellZ) {
        int mask = 0;
        if (edgeOpen(seed, cellX, cellZ, 0)) mask |= NORTH;
        if (edgeOpen(seed, cellX + 1, cellZ, 1)) mask |= EAST;
        if (edgeOpen(seed, cellX, cellZ + 1, 0)) mask |= SOUTH;
        if (edgeOpen(seed, cellX, cellZ, 1)) mask |= WEST;
        return mask;
    }

    private static String chooseRoom(List<RoomOption> options, RandomSource random) {
        int total = options.stream().mapToInt(RoomOption::weight).sum();
        int roll = random.nextInt(total);
        for (RoomOption option : options) {
            if (roll < option.weight()) return option.path();
            roll -= option.weight();
        }
        return options.get(options.size() - 1).path();
    }

    private static Identifier roomId(String size, String room) {
        return Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon/" + size + "/" + room);
    }

    private static int fillContainer(ServerLevel level, Container container, RandomSource random,
                                      List<Holder.Reference<Enchantment>> eligible) {
        int slots = container.getContainerSize();
        if (slots <= 0 || eligible.isEmpty()) return 0;
        int target = 1 + random.nextInt(Math.min(3, slots));
        int placed = 0;
        for (int attempt = 0; attempt < slots * 2 && placed < target; attempt++) {
            int slot = random.nextInt(slots);
            if (!container.getItem(slot).isEmpty()) continue;
            Holder<Enchantment> selected = eligible.get(random.nextInt(eligible.size()));
            int min = Math.max(1, selected.value().getMinLevel());
            int max = Math.max(min, selected.value().getMaxLevel());
            int levelValue = min + random.nextInt(max - min + 1);
            ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
            ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
            stored.set(selected, levelValue);
            book.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
            container.setItem(slot, book);
            placed++;
        }
        if (placed > 0) container.setChanged();
        return placed;
    }

    private static long mix64(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    static int fillContainerForGameTest(ServerLevel level, Container container, RandomSource random) {
        List<Holder.Reference<Enchantment>> eligible = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .listElements().filter(holder -> holder.unwrapKey().map(key -> {
                    String namespace = key.identifier().getNamespace();
                    return namespace.equals("minecraft") || namespace.equals(ArcaneVault.MOD_ID);
                }).orElse(false)).toList();
        return fillContainer(level, container, random, eligible);
    }
    static List<String> smallRoomNamesForGameTest() { return SMALL_ROOMS.stream().map(RoomOption::path).toList(); }
    static List<String> largeRoomNamesForGameTest() { return LARGE_ROOMS.stream().map(RoomOption::path).toList(); }
}