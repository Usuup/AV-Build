package com.usuup.arcanevault;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Deterministic unbounded 9-block Dungeon grid. All world mutation is tick-budgeted by GroupBuilder. */
public final class DungeonGenerator {
    public static final int CELL_SIZE = 9;
    public static final int ROOM_HEIGHT = 9;
    public static final int LARGE_SIZE = 18;
    public static final float LARGE_ROOM_CHANCE = 0.08F;
    private static final long MOB_SPAWN_SALT = 0x4D4F42535041574EL;
    public static final BlockPos GRID_ORIGIN = new BlockPos(0, 63, 0);
    private static final long GRID_SALT = 0x415243414E45564CL;
    private static final int CLEAR_BLOCKS_PER_STEP = LARGE_SIZE * LARGE_SIZE * ROOM_HEIGHT;
    private static final int LOOT_POSITIONS_PER_STEP = LARGE_SIZE * LARGE_SIZE * ROOM_HEIGHT;
    private static final int ENTITY_DISCARDS_PER_STEP = 64;

    private record RoomOption(String path, int weight) { }
    private static final List<RoomOption> SMALL_ROOMS = List.of(
            new RoomOption("normal_room", 60), new RoomOption("arch_room", 5),
            new RoomOption("house_room", 4), new RoomOption("ladder_room1", 2),
            new RoomOption("ladder_room2", 2), new RoomOption("ladder_room3", 2),
            new RoomOption("ladder_room4", 2), new RoomOption("pillar_room", 4),
            new RoomOption("supply_room1", 2), new RoomOption("supply_room2", 2),
            new RoomOption("supply_room3", 2), new RoomOption("tree_room", 2),
            new RoomOption("well_room", 3)
    );
    private static final List<RoomOption> LARGE_ROOMS = List.of(
            new RoomOption("execution_room", 1), new RoomOption("market_room", 0),
            new RoomOption("meeting_room", 1)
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
        private enum Phase { CLEAR_ENTITIES, CLEAR_BLOCKS, SELECT, PLACE_TEMPLATE, SPAWN_MOBS, LOOT, FINALIZE, DONE, ABORTED }
        private static final class TemplatePlan {
            final StructureTemplate template;
            final BlockPos origin;
            final boolean spawnMobs;
            final Rotation rotation;
            TemplatePlan(StructureTemplate template, BlockPos origin, boolean spawnMobs, Rotation rotation) {
                this.template = template;
                this.origin = origin;
                this.spawnMobs = spawnMobs;
                this.rotation = rotation;
            }
        }

        private final ServerLevel level;
        private final int anchorX;
        private final int anchorZ;
        private final long sessionId;
        private final BlockPos origin;
        private final long seed;
        private final RandomSource random;
        private final RandomSource mobRandom;
        private final List<Entity> entities;
        private final List<TemplatePlan> plans = new ArrayList<>();
        private final List<Holder.Reference<Enchantment>> eligibleEnchantments;
        private Phase phase = Phase.CLEAR_ENTITIES;
        private int entityIndex;
        private int blockIndex;
        private int planIndex;
        private int spawnIndex;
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
            this.mobRandom = RandomSource.create(mix64(seed ^ MOB_SPAWN_SALT));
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
                        if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    }
                    if (blockIndex >= LARGE_SIZE * LARGE_SIZE * ROOM_HEIGHT) phase = Phase.SELECT;
                }
                case SELECT -> selectTemplates();
                case PLACE_TEMPLATE -> placeTemplateBlocks();
                case SPAWN_MOBS -> populateRoomMobs();
                case LOOT -> populateLoot();
                case FINALIZE -> {
                    DungeonSavedData state = DungeonSavedData.get(level);
                    // The owning queue validates its sessionId before every step and discards stale builders.
                    for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) state.stampCell(anchorX + dx, anchorZ + dz);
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
            DungeonSavedData state = DungeonSavedData.get(level);
            if (touchesSpawnCore(anchorX, anchorZ) && !state.isSpawnRoomInitialized()
                    && !ensureStaticSpawnRoom(level)) {
                phase = Phase.ABORTED;
                return;
            }
            large = !touchesSpawnCore(anchorX, anchorZ) && random.nextFloat() < LARGE_ROOM_CHANCE;
            if (large) {
                addPlan(manager, roomId("18x9x18", chooseRoom(LARGE_ROOMS, random)), origin, LARGE_SIZE, true, randomRotation(random));
            } else {
                for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) {
                    int x = anchorX + dx, z = anchorZ + dz;
                    long cellSeed = mix64(DungeonSavedData.get(level).sessionSeed() ^ GRID_SALT
                            ^ ((long) x * 0x9E3779B97F4A7C15L)
                            ^ ((long) z * 0xC2B2AE3D27D4EB4FL));
                    RandomSource cellRandom = RandomSource.create(cellSeed);
                    if (state.isPermanentSpawnCell(x, z)) continue;
                    String room = chooseRoom(SMALL_ROOMS, cellRandom);
                    addPlan(manager, roomId("9x9x9", room), cellOrigin(GRID_ORIGIN, x, z), CELL_SIZE, true,
                            randomRotation(cellRandom));
                }
            }
            int expectedPlans = large ? 1 : 0;
            if (!large) {
                for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) {
                    if (!state.isPermanentSpawnCell(anchorX + dx, anchorZ + dz)) expectedPlans++;
                }
            }
            if (plans.size() != expectedPlans) { phase = Phase.ABORTED; return; }
            planIndex = 0;
            phase = plans.isEmpty() ? Phase.FINALIZE : Phase.PLACE_TEMPLATE;
        }

        private void addPlan(StructureTemplateManager manager, Identifier id, BlockPos at, int expectedWidth,
                             boolean spawnMobs, Rotation rotation) {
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
            plans.add(new TemplatePlan(template, at, spawnMobs, rotation));
        }

        private void placeTemplateBlocks() {
            TemplatePlan plan = plans.get(planIndex);
            StructurePlaceSettings settings = new StructurePlaceSettings().setIgnoreEntities(true)
                    .setRotation(plan.rotation);
            // Rotate around the authored origin; the vanilla helper compensates the rotated footprint.
            var size = plan.template.getSize();
            BlockPos placementOrigin = StructureTemplate.getZeroPositionWithTransform(plan.origin, Mirror.NONE,
                    plan.rotation, size.getX(), size.getZ());
            // Native palette placement preserves authored NBT and avoids registry-wide filtering per room.
            plan.template.placeInWorld(level, placementOrigin, plan.origin, settings, random, 2);
            planIndex++;
            if (planIndex >= plans.size()) phase = Phase.SPAWN_MOBS;
        }

        private void populateRoomMobs() {
            TemplatePlan plan = plans.get(spawnIndex);
            if (plan.spawnMobs) {
                DungeonMobService.spawnRoomMobs(level, plan.origin, plan.template.getSize().getX(), mobRandom);
            }
            spawnIndex++;
            if (spawnIndex >= plans.size()) phase = Phase.LOOT;
        }

        private void populateLoot() {
            int end = Math.min(LARGE_SIZE * LARGE_SIZE * ROOM_HEIGHT, lootIndex + LOOT_POSITIONS_PER_STEP);
            while (lootIndex < end) {
                BlockPos pos = positionAt(origin, lootIndex++);
                if (isStaticSpawnRoomPosition(pos)) continue;
                BlockEntity be = level.getBlockEntity(pos);
                if (be instanceof Container container) fillContainer(level, container, random, eligibleEnchantments);
            }
            if (lootIndex >= LARGE_SIZE * LARGE_SIZE * ROOM_HEIGHT) phase = Phase.FINALIZE;
        }
    }

    private static BlockPos positionAt(BlockPos origin, int index) {
        int x = index % LARGE_SIZE;
        int z = (index / LARGE_SIZE) % LARGE_SIZE;
        int y = index / (LARGE_SIZE * LARGE_SIZE);
        return origin.offset(x, y, z);
    }

    private static boolean touchesSpawnCore(int anchorX, int anchorZ) {
        return anchorX <= 1 && anchorX + 1 >= -1 && anchorZ <= 1 && anchorZ + 1 >= -1;
    }

    private static Rotation randomRotation(RandomSource random) {
        return Rotation.values()[random.nextInt(Rotation.values().length)];
    }

    private static BlockPos cellOrigin(BlockPos centerFloor, int cellX, int cellZ) {
        return centerFloor.offset(cellX * CELL_SIZE - 4, 0, cellZ * CELL_SIZE - 4);
    }
    public static boolean isStaticSpawnRoomPosition(BlockPos pos) {
        return pos.getY() >= GRID_ORIGIN.getY() && pos.getY() < GRID_ORIGIN.getY() + ROOM_HEIGHT
                && pos.getX() >= -13 && pos.getX() <= 13 && pos.getZ() >= -13 && pos.getZ() <= 13;
    }
    /** Places a permanent 3x3 core of authored Normal Rooms around the Dungeon origin. */
    public static boolean ensureStaticSpawnRoom(ServerLevel level) {
        DungeonSavedData saved = DungeonSavedData.get(level);
        if (saved.isSpawnRoomInitialized()) return true;
        boolean preserveLegacyCenter = saved.isLegacySpawnRoomInitialized();
        for (int cellX = -1; cellX <= 1; cellX++) {
            for (int cellZ = -1; cellZ <= 1; cellZ++) {
                if (preserveLegacyCenter && cellX == 0 && cellZ == 0) continue;
                if (!placeAuthoredNormalRoom(level, cellOrigin(GRID_ORIGIN, cellX, cellZ), level.getRandom())) return false;
            }
        }
        saved.markSpawnRoomInitialized();
        return true;
    }

    public static boolean isStaticSpawnRoomCell(int cellX, int cellZ) {
        return cellX >= -1 && cellX <= 1 && cellZ >= -1 && cellZ <= 1;
    }

    private static boolean placeAuthoredNormalRoom(ServerLevel level, BlockPos origin, RandomSource random) {
        return placeAuthoredNormalRoom(level, origin, random, randomRotation(random));
    }

    private static boolean placeAuthoredNormalRoom(ServerLevel level, BlockPos origin, RandomSource random, Rotation rotation) {
        StructureTemplate template = level.getServer().getStructureTemplateManager()
                .get(roomId("9x9x9", "normal_room")).orElse(null);
        if (template == null || template.getSize().getX() != CELL_SIZE
                || template.getSize().getY() != ROOM_HEIGHT
                || template.getSize().getZ() != CELL_SIZE) return false;
        StructurePlaceSettings settings = new StructurePlaceSettings().setIgnoreEntities(true).setRotation(rotation);
        BlockPos placementOrigin = StructureTemplate.getZeroPositionWithTransform(origin, Mirror.NONE, rotation,
                CELL_SIZE, CELL_SIZE);
        template.placeInWorld(level, placementOrigin, origin, settings, random, 2);
        return true;
    }

    static boolean placeStaticSpawnRoomAtForGameTest(ServerLevel level, BlockPos origin) {
        return placeAuthoredNormalRoom(level, origin, level.getRandom(), Rotation.NONE);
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
    static int roomChancePercentForGameTest(String roomName) {
        for (RoomOption option : SMALL_ROOMS) if (option.path().equals(roomName)) return option.weight();
        int largeWeightTotal = LARGE_ROOMS.stream().mapToInt(RoomOption::weight).sum();
        for (RoomOption option : LARGE_ROOMS) if (option.path().equals(roomName)) {
            return largeWeightTotal == 0 ? 0 : Math.round(LARGE_ROOM_CHANCE * 100.0F * option.weight() / largeWeightTotal);
        }
        return -1;
    }
    static int totalRoomChancePercentForGameTest() {
        return SMALL_ROOMS.stream().mapToInt(RoomOption::weight).sum() + Math.round(LARGE_ROOM_CHANCE * 100.0F);
    }
}