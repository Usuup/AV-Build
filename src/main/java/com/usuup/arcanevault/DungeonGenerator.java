package com.usuup.arcanevault;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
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
    private static final int MAX_SAFE_BOOK_ENCHANTMENT_LEVEL = 255;
    private static final TagKey<Enchantment> QUEST_GATED_ENCHANTMENTS = TagKey.create(
            Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "quest_gated"));
    private static final TagKey<Enchantment> DUNGEON_LOOT_COMMON = TagKey.create(
            Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon_loot_common"));
    private static final TagKey<Enchantment> DUNGEON_LOOT_UNCOMMON = TagKey.create(
            Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon_loot_uncommon"));
    private static final TagKey<Enchantment> DUNGEON_LOOT_RARE = TagKey.create(
            Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon_loot_rare"));
    private static final TagKey<Enchantment> DUNGEON_LOOT_VERY_RARE = TagKey.create(
            Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon_loot_very_rare"));
    private static final TagKey<Enchantment> DUNGEON_LOOT_RELIC = TagKey.create(
            Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon_loot_relic"));
    private static final TagKey<Enchantment> VANILLA_TREASURE_ENCHANTMENTS = TagKey.create(
            Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("minecraft", "treasure"));

    private record RoomOption(String path, int weight) { }
    private enum BookTarget { ARMOR, WEAPON, RANGED }
    private static final List<String> NEW_SMALL_ROOM_TEMPLATES = List.of(
            "crypt_room",
            "forge_room",
            "library_room",
            "archive_room",
            "alchemy_room",
            "armory_room",
            "greenhouse_room",
            "mushroom_room",
            "crystal_room",
            "fountain_room",
            "prison_room",
            "watch_room",
            "mine_room",
            "redstone_room",
            "shrine_room",
            "workshop_room"
    );
    private static final List<String> NEW_LARGE_ROOM_TEMPLATES = List.of(
            "grand_hall_room",
            "barracks_room",
            "library_hall_room",
            "ritual_chamber_room"
    );
    private static final List<RoomOption> VERTICAL_SMALL_ROOMS = List.of(
            new RoomOption("vertical_watchtower", 0)
    );
    private static final List<RoomOption> SMALL_ROOMS = List.of(
            new RoomOption("normal_room", 60), new RoomOption("arch_room", 5),
            new RoomOption("house_room", 4), new RoomOption("ladder_room1", 2),
            new RoomOption("ladder_room2", 2), new RoomOption("ladder_room3", 2),
            new RoomOption("ladder_room4", 2), new RoomOption("pillar_room", 4),
            new RoomOption("supply_room1", 2), new RoomOption("supply_room2", 2),
            new RoomOption("supply_room3", 2), new RoomOption("tree_room", 2),
            new RoomOption("well_room", 3),
            new RoomOption("crypt_room", 0),
            new RoomOption("forge_room", 0),
            new RoomOption("library_room", 0),
            new RoomOption("archive_room", 0),
            new RoomOption("alchemy_room", 0),
            new RoomOption("armory_room", 0),
            new RoomOption("greenhouse_room", 0),
            new RoomOption("mushroom_room", 0),
            new RoomOption("crystal_room", 0),
            new RoomOption("fountain_room", 0),
            new RoomOption("prison_room", 0),
            new RoomOption("watch_room", 0),
            new RoomOption("mine_room", 0),
            new RoomOption("redstone_room", 0),
            new RoomOption("shrine_room", 0),
            new RoomOption("workshop_room", 0)
    );
    private static final List<RoomOption> LARGE_ROOMS = List.of(
            new RoomOption("execution_room", 1), new RoomOption("market_room", 0),
            new RoomOption("meeting_room", 1),
            new RoomOption("grand_hall_room", 0),
            new RoomOption("barracks_room", 0),
            new RoomOption("library_hall_room", 0),
            new RoomOption("ritual_chamber_room", 0)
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
        return new GroupBuilder(level, anchorX, anchorZ, sessionId, null);
    }

    static GroupBuilder createGroupBuilderWithVerticalRoomForGameTest(ServerLevel level, int anchorX, int anchorZ,
                                                                        long sessionId, String roomName) {
        return new GroupBuilder(level, anchorX, anchorZ, sessionId, roomName);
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
        private final int effectiveLevel;
        private final RandomSource random;
        private final RandomSource mobRandom;
        private final List<Entity> entities;
        private final List<TemplatePlan> plans = new ArrayList<>();
        private final List<Holder.Reference<Enchantment>> eligibleEnchantments;
        private Phase phase = Phase.CLEAR_ENTITIES;
        private int entityIndex;
        private int blockIndex;
        private final int clearHeight;
        private final String forcedVerticalRoomName;
        private boolean forcedVerticalRoomUsed;
        private int generatedHeight = ROOM_HEIGHT;
        private int planIndex;
        private int spawnIndex;
        private int lootIndex;
        private boolean large;

        private GroupBuilder(ServerLevel level, int anchorX, int anchorZ, long sessionId, String forcedVerticalRoomName) {
            this.forcedVerticalRoomName = forcedVerticalRoomName;
            this.level = level;
            this.anchorX = anchorX;
            this.anchorZ = anchorZ;
            this.sessionId = sessionId;
            this.origin = cellOrigin(GRID_ORIGIN, anchorX, anchorZ);
            this.seed = mix64(DungeonSavedData.get(level).sessionSeed() ^ GRID_SALT
                    ^ ((long) anchorX * 0x9E3779B97F4A7C15L)
                    ^ ((long) anchorZ * 0xC2B2AE3D27D4EB4FL));
            this.effectiveLevel = effectiveLevelForGroup(level, origin);
            this.random = RandomSource.create(seed);
            this.mobRandom = RandomSource.create(mix64(seed ^ MOB_SPAWN_SALT));
            this.clearHeight = DungeonSavedData.get(level).groupHeight(anchorX, anchorZ);
            BlockPos max = origin.offset(LARGE_SIZE - 1, clearHeight - 1, LARGE_SIZE - 1);
            this.entities = new ArrayList<>(level.getEntities((Entity) null,
                    new AABB(origin.getX(), origin.getY(), origin.getZ(),
                            max.getX() + 1.0D, max.getY() + 1.0D, max.getZ() + 1.0D),
                    entity -> !(entity instanceof Player)));
            this.eligibleEnchantments = eligibleEnchantments(level);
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
                    int clearPositions = LARGE_SIZE * LARGE_SIZE * clearHeight;
                    int end = Math.min(clearPositions, blockIndex + CLEAR_BLOCKS_PER_STEP);
                    while (blockIndex < end) {
                        BlockPos pos = positionAt(origin, blockIndex++);
                        if (DungeonSavedData.get(level).isSpawnRoomInitialized() && isStaticSpawnRoomPosition(pos)) continue;
                        BlockEntity be = level.getBlockEntity(pos);
                        if (be instanceof Container container) container.clearContent();
                        if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    }
                    if (blockIndex >= clearPositions) phase = Phase.SELECT;
                }
                case SELECT -> selectTemplates();
                case PLACE_TEMPLATE -> placeTemplateBlocks();
                case SPAWN_MOBS -> populateRoomMobs();
                case LOOT -> populateLoot();
                case FINALIZE -> {
                    DungeonSavedData state = DungeonSavedData.get(level);
                    // The owning queue validates its sessionId before every step and discards stale builders.
                    for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++)
                        state.stampCell(anchorX + dx, anchorZ + dz, generatedHeight);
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
            large = forcedVerticalRoomName == null && !touchesSpawnCore(anchorX, anchorZ)
                    && random.nextFloat() < LARGE_ROOM_CHANCE;
            if (large) {
                String largeCategory = chooseRoom(LARGE_ROOMS, random);
                String room = chooseLargeRoomVariant(largeCategory, random);
                addPlan(manager, roomId("18x9x18", room), origin, LARGE_SIZE, true, randomRotation(random));
            } else {
                for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) {
                    int x = anchorX + dx, z = anchorZ + dz;
                    long cellSeed = mix64(DungeonSavedData.get(level).sessionSeed() ^ GRID_SALT
                            ^ ((long) x * 0x9E3779B97F4A7C15L)
                            ^ ((long) z * 0xC2B2AE3D27D4EB4FL));
                    RandomSource cellRandom = RandomSource.create(cellSeed);
                    if (state.isPermanentSpawnCell(x, z)) continue;
                    String room;
                    if (forcedVerticalRoomName != null && !forcedVerticalRoomUsed) {
                        room = forcedVerticalRoomName;
                        forcedVerticalRoomUsed = true;
                    } else {
                        String category = chooseRoom(SMALL_ROOMS, cellRandom);
                        room = chooseSmallRoomVariant(category, cellRandom);
                    }
                    String folder = isVerticalSmallRoom(room) ? "9x27x9" : "9x9x9";
                    addPlan(manager, roomId(folder, room), cellOrigin(GRID_ORIGIN, x, z), CELL_SIZE, true,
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
            generatedHeight = plans.stream().mapToInt(plan -> plan.template.getSize().getY())
                    .max().orElse(ROOM_HEIGHT);
            for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++)
                state.setCellHeight(anchorX + dx, anchorZ + dz, generatedHeight);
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
            if (size.getX() != expectedWidth || size.getY() < ROOM_HEIGHT || size.getY() > 27
                    || size.getY() % ROOM_HEIGHT != 0 || size.getZ() != expectedWidth) {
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
            sanitizeRoomFootprint(level, plan.origin, size.getX(), size.getY(), size.getZ());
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
            int end = Math.min(LARGE_SIZE * LARGE_SIZE * generatedHeight, lootIndex + LOOT_POSITIONS_PER_STEP);
            while (lootIndex < end) {
                BlockPos pos = positionAt(origin, lootIndex++);
                if (isStaticSpawnRoomPosition(pos)) continue;
                BlockEntity be = level.getBlockEntity(pos);
                if (be instanceof Container container)
                    fillContainer(level, container, pos, random, eligibleEnchantments, effectiveLevel);
            }
            if (lootIndex >= LARGE_SIZE * LARGE_SIZE * generatedHeight) phase = Phase.FINALIZE;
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

    static BlockPos cellOrigin(BlockPos centerFloor, int cellX, int cellZ) {
        return centerFloor.offset(cellX * CELL_SIZE - 4, 0, cellZ * CELL_SIZE - 4);
    }
    public static boolean isStaticSpawnRoomPosition(BlockPos pos) {
        return pos.getY() >= GRID_ORIGIN.getY() && pos.getY() < GRID_ORIGIN.getY() + ROOM_HEIGHT
                && pos.getX() >= -13 && pos.getX() <= 13 && pos.getZ() >= -13 && pos.getZ() <= 13;
    }
    /** Places a permanent 3x3 core of authored Normal Rooms around the Dungeon origin. */
    public static boolean ensureStaticSpawnRoom(ServerLevel level) {
        DungeonSavedData saved = DungeonSavedData.get(level);
        if (saved.isSpawnRoomInitialized()) {
            sanitizeRoomFootprint(level, new BlockPos(-13, GRID_ORIGIN.getY(), -13), 27, ROOM_HEIGHT, 27);
            return true;
        }
        boolean preserveLegacyCenter = saved.isLegacySpawnRoomInitialized();
        for (int cellX = -1; cellX <= 1; cellX++) {
            for (int cellZ = -1; cellZ <= 1; cellZ++) {
                if (preserveLegacyCenter && cellX == 0 && cellZ == 0) continue;
                if (!placeAuthoredNormalRoom(level, cellOrigin(GRID_ORIGIN, cellX, cellZ), level.getRandom())) return false;
            }
        }
        saved.markSpawnRoomInitialized();
        sanitizeRoomFootprint(level, new BlockPos(-13, GRID_ORIGIN.getY(), -13), 27, ROOM_HEIGHT, 27);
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
        sanitizeRoomFootprint(level, origin, CELL_SIZE, ROOM_HEIGHT, CELL_SIZE);
        return true;
    }

    static boolean placeStaticSpawnRoomAtForGameTest(ServerLevel level, BlockPos origin) {
        return placeAuthoredNormalRoom(level, origin, level.getRandom(), Rotation.NONE);
    }
    /**
     * Repairs only known stray artifacts from structure placement. Authored Soul Lanterns
     * with valid support remain untouched; the obsolete spruce-door block is never part
     * of the approved room palette and is removed if it appears.
     */
    private static void sanitizeRoomFootprint(ServerLevel level, BlockPos origin,
                                              int width, int height, int depth) {
        for (int x = 0; x < width; x++) for (int y = 0; y < height; y++) for (int z = 0; z < depth; z++) {
            BlockPos pos = origin.offset(x, y, z);
            var state = level.getBlockState(pos);
            if (state.is(Blocks.SPRUCE_DOOR)
                    || (state.is(Blocks.SOUL_LANTERN) && !state.canSurvive(level, pos))) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        AABB area = new AABB(origin.getX(), origin.getY(), origin.getZ(),
                origin.getX() + width, origin.getY() + height, origin.getZ() + depth);
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, area,
                entity -> entity.getItem().is(Items.SOUL_LANTERN) || entity.getItem().is(Items.SPRUCE_DOOR))) {
            item.discard();
        }
    }

    static void sanitizeRoomFootprintForGameTest(ServerLevel level, BlockPos origin,
                                                 int width, int height, int depth) {
        sanitizeRoomFootprint(level, origin, width, height, depth);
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

    private static List<String> smallRoomVariants(String category) {
        return switch (category) {
            case "arch_room" -> List.of("arch_room", "crypt_room", "watch_room", "shrine_room",
                    "prison_room", "vertical_watchtower");
            case "house_room" -> List.of("house_room", "greenhouse_room", "workshop_room",
                    "library_room", "archive_room");
            case "pillar_room" -> List.of("pillar_room", "forge_room", "armory_room", "redstone_room", "mine_room");
            case "tree_room" -> List.of("tree_room", "mushroom_room");
            case "well_room" -> List.of("well_room", "fountain_room", "crystal_room", "alchemy_room");
            default -> List.of(category);
        };
    }

    private static List<String> largeRoomVariants(String category) {
        return switch (category) {
            case "execution_room" -> List.of("execution_room", "barracks_room", "ritual_chamber_room");
            case "meeting_room" -> List.of("meeting_room", "grand_hall_room", "library_hall_room");
            default -> List.of(category);
        };
    }

    private static String chooseSmallRoomVariant(String category, RandomSource random) {
        List<String> variants = smallRoomVariants(category);
        return variants.get(random.nextInt(variants.size()));
    }

    private static String chooseLargeRoomVariant(String category, RandomSource random) {
        List<String> variants = largeRoomVariants(category);
        return variants.get(random.nextInt(variants.size()));
    }

    private static Identifier roomId(String size, String room) {
        return Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon/" + size + "/" + room);
    }

    static boolean newRoomTemplatesAreRegisteredWithZeroWeightForGameTest() {
        return NEW_SMALL_ROOM_TEMPLATES.size() == 16 && NEW_LARGE_ROOM_TEMPLATES.size() == 4
                && NEW_SMALL_ROOM_TEMPLATES.stream().allMatch(name -> SMALL_ROOMS.stream()
                    .anyMatch(room -> room.path().equals(name) && room.weight() == 0)
                    && List.of("arch_room", "house_room", "pillar_room", "tree_room", "well_room")
                        .stream().anyMatch(category -> smallRoomVariants(category).contains(name)))
                && NEW_LARGE_ROOM_TEMPLATES.stream().allMatch(name -> LARGE_ROOMS.stream()
                    .anyMatch(room -> room.path().equals(name) && room.weight() == 0)
                    && List.of("execution_room", "meeting_room")
                        .stream().anyMatch(category -> largeRoomVariants(category).contains(name)));
    }

    private static int fillContainer(ServerLevel level, Container container, BlockPos pos, RandomSource random,
                                      List<Holder.Reference<Enchantment>> eligible, int effectiveLevel) {
        boolean hasEmptySlot = false;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (container.getItem(slot).isEmpty()) {
                hasEmptySlot = true;
                break;
            }
        }
        if (!hasEmptySlot) return 0;
        DungeonMobService.Rarity rarity = DungeonMobService.rollRarity(random, effectiveLevel);
        return fillContainerWithRolls(level, container, pos, random, eligible, effectiveLevel, rarity,
                random.nextDouble(), random.nextDouble());
    }

    private static int fillContainerWithRolls(ServerLevel level, Container container, BlockPos pos, RandomSource random,
                                              List<Holder.Reference<Enchantment>> eligible, int effectiveLevel,
                                              DungeonMobService.Rarity rarity, double bookRoll, double karshaRoll) {
        List<Integer> emptySlots = new ArrayList<>();
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (container.getItem(slot).isEmpty()) emptySlots.add(slot);
        }
        if (emptySlots.isEmpty()) return 0;

        double score = DungeonMobService.lootScore(effectiveLevel, rarity);
        int placed = 0;
        if (bookRoll < bookAppearanceChance(score) && !eligible.isEmpty()) {
            ItemStack book = createEnchantedBook(effectiveLevel, rarity, score, random, eligible);
            if (!book.isEmpty()) {
                int slot = emptySlots.remove(random.nextInt(emptySlots.size()));
                container.setItem(slot, book);
                placed++;
            }
        }

        if (karshaRoll < DungeonMobService.karshaDropChance(effectiveLevel, rarity)) {
            int remaining = DungeonMobService.karshaQuantity(effectiveLevel, rarity);
            while (remaining > 0 && !emptySlots.isEmpty()) {
                int count = Math.min(KarshaItem.MAX_STACK_SIZE, remaining);
                int slot = emptySlots.remove(random.nextInt(emptySlots.size()));
                container.setItem(slot, KarshaItem.createStack(count));
                remaining -= count;
                placed++;
            }
            while (remaining > 0) {
                int count = Math.min(KarshaItem.MAX_STACK_SIZE, remaining);
                level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level,
                        pos.getX() + 0.5D, pos.getY() + 0.25D, pos.getZ() + 0.5D, KarshaItem.createStack(count)));
                remaining -= count;
                placed++;
            }
        }
        placed += fillGeneralLoot(level, container, emptySlots, effectiveLevel, rarity, score, random);
        if (placed > 0) container.setChanged();
        return placed;
    }

    private static double bookAppearanceChance(double score) {
        return 0.05D;
    }
    private static int fillGeneralLoot(ServerLevel level, Container container, List<Integer> emptySlots,
                                       int effectiveLevel, DungeonMobService.Rarity rarity, double score,
                                       RandomSource random) {
        int desired = 1 + random.nextInt(3);
        int placed = 0;
        for (int rollIndex = 0; rollIndex < desired && !emptySlots.isEmpty(); rollIndex++) {
            ItemStack reward = createGeneralLootReward(level, effectiveLevel, rarity, score, random);
            if (reward.isEmpty()) continue;
            int slot = emptySlots.remove(random.nextInt(emptySlots.size()));
            container.setItem(slot, reward);
            placed++;
        }
        return placed;
    }

    private static ItemStack createGeneralLootReward(ServerLevel level, int effectiveLevel,
                                                      DungeonMobService.Rarity rarity, double score,
                                                      RandomSource random) {
        int quality = qualityIndexForLootScore(score);
        int equipmentWeight = 25 + (int) Math.round(score * 15.0D);
        int roll = random.nextInt(100);
        if (roll < equipmentWeight) return createEquipmentReward(level, quality, rarity, score, random);
        if (roll < equipmentWeight + 30) return createFoodReward(score, random);
        if (roll < equipmentWeight + 35) return FireballItem.createStack();
        return createMiscReward(score, random);
    }

    static int qualityIndexForLootScore(double score) {
        return Math.max(0, Math.min(5, (int) Math.round(Math.max(0.0D, Math.min(1.0D, score)) * 5.0D)));
    }

    private static ItemStack createEquipmentReward(ServerLevel level, int quality,
                                                    DungeonMobService.Rarity rarity, double score,
                                                    RandomSource random) {
        Item item;
        int type = random.nextInt(100);
        if (type < 38) {
            int slot = random.nextInt(4);
            item = switch (slot) {
                case 0 -> new Item[]{Items.LEATHER_HELMET, Items.COPPER_HELMET, Items.CHAINMAIL_HELMET,
                        Items.IRON_HELMET, Items.DIAMOND_HELMET, Items.NETHERITE_HELMET}[quality];
                case 1 -> new Item[]{Items.LEATHER_CHESTPLATE, Items.COPPER_CHESTPLATE, Items.CHAINMAIL_CHESTPLATE,
                        Items.IRON_CHESTPLATE, Items.DIAMOND_CHESTPLATE, Items.NETHERITE_CHESTPLATE}[quality];
                case 2 -> new Item[]{Items.LEATHER_LEGGINGS, Items.COPPER_LEGGINGS, Items.CHAINMAIL_LEGGINGS,
                        Items.IRON_LEGGINGS, Items.DIAMOND_LEGGINGS, Items.NETHERITE_LEGGINGS}[quality];
                default -> new Item[]{Items.LEATHER_BOOTS, Items.COPPER_BOOTS, Items.CHAINMAIL_BOOTS,
                        Items.IRON_BOOTS, Items.DIAMOND_BOOTS, Items.NETHERITE_BOOTS}[quality];
            };
        } else if (type < 72) {
            int weapon = random.nextInt(100);
            if (weapon < 12) item = Items.BOW;
            else if (weapon < 22) item = Items.CROSSBOW;
            else if (weapon < 60) item = new Item[]{Items.WOODEN_SWORD, Items.STONE_SWORD, Items.COPPER_SWORD,
                    Items.IRON_SWORD, Items.DIAMOND_SWORD, Items.NETHERITE_SWORD}[quality];
            else item = new Item[]{Items.WOODEN_AXE, Items.STONE_AXE, Items.COPPER_AXE,
                    Items.IRON_AXE, Items.DIAMOND_AXE, Items.NETHERITE_AXE}[quality];
        } else {
            int tool = random.nextInt(3);
            int tier = quality == 0 ? 0 : quality <= 2 ? 1 : quality == 3 ? 2 : quality;
            item = switch (tool) {
                case 0 -> new Item[]{Items.WOODEN_PICKAXE, Items.STONE_PICKAXE, Items.IRON_PICKAXE,
                        Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE}[tier];
                case 1 -> new Item[]{Items.WOODEN_SHOVEL, Items.STONE_SHOVEL, Items.IRON_SHOVEL,
                        Items.IRON_SHOVEL, Items.DIAMOND_SHOVEL, Items.NETHERITE_SHOVEL}[tier];
                default -> new Item[]{Items.WOODEN_HOE, Items.STONE_HOE, Items.IRON_HOE,
                        Items.IRON_HOE, Items.DIAMOND_HOE, Items.NETHERITE_HOE}[tier];
            };
        }
        ItemStack stack = new ItemStack(item);
        DungeonMobService.enchantContainerEquipment(level, stack, quality, rarity, score, random);
        return stack;
    }

    private static ItemStack createFoodReward(double score, RandomSource random) {
        Item[] foods = {Items.BREAD, Items.BAKED_POTATO, Items.COOKED_BEEF, Items.COOKED_PORKCHOP,
                Items.GOLDEN_CARROT, Items.APPLE, Items.COOKED_CHICKEN, Items.CARROT};
        Item food = foods[random.nextInt(foods.length)];
        int maximum = 2 + (int) Math.floor(Math.max(0.0D, Math.min(1.0D, score)) * 5.0D);
        return new ItemStack(food, 1 + random.nextInt(maximum));
    }

    private static ItemStack createMiscReward(double score, RandomSource random) {
        Item[] misc = {Items.PAPER, Items.LEATHER, Items.STICK, Items.STRING, Items.BONE, Items.ROTTEN_FLESH,
                Items.SPIDER_EYE, Items.ARROW, Items.FEATHER, Items.FLINT, Items.COAL, Items.GUNPOWDER};
        Item item = misc[random.nextInt(misc.length)];
        int maximum = 2 + (int) Math.floor(Math.max(0.0D, Math.min(1.0D, score)) * 6.0D);
        return new ItemStack(item, 1 + random.nextInt(maximum));
    }


    private static int bookEnchantmentCount(double score, double roll) {
        double safeScore = Math.max(0.0D, Math.min(1.0D, score));
        double one = 0.78D - 0.33D * safeScore;
        double two = 0.18D + 0.17D * safeScore;
        double three = 0.035D + 0.125D * safeScore;
        if (roll < one) return 1;
        if (roll < one + two) return 2;
        if (roll < one + two + three) return 3;
        return 4;
    }

    private static ItemStack createEnchantedBook(int effectiveLevel, DungeonMobService.Rarity rarity, double score,
                                                  RandomSource random, List<Holder.Reference<Enchantment>> eligible) {
        BookTarget[] targets = BookTarget.values();
        int targetStart = random.nextInt(targets.length);
        List<Holder.Reference<Enchantment>> candidates = List.of();
        for (int offset = 0; offset < targets.length; offset++) {
            BookTarget target = targets[(targetStart + offset) % targets.length];
            List<Holder.Reference<Enchantment>> compatible = eligible.stream()
                    .filter(holder -> supportsTarget(holder.value(), target)).toList();
            if (!compatible.isEmpty()) {
                candidates = compatible;
                break;
            }
        }
        if (candidates.isEmpty()) return ItemStack.EMPTY;

        int desiredCount = bookEnchantmentCount(score, random.nextDouble());
        List<Holder.Reference<Enchantment>> selected = weightedEnchantments(candidates, desiredCount, random);
        if (selected.isEmpty()) return ItemStack.EMPTY;

        int levelBonus = Math.max(0, (Math.max(1, effectiveLevel) - 1) / 20);
        int rarityBonus = switch (rarity) {
            case COMMON -> 0;
            case UNCOMMON -> 0;
            case RARE -> 1;
            case EPIC -> 2;
            case LEGENDARY -> 3;
            case MYTHIC -> 4;
        };
        ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        for (Holder.Reference<Enchantment> holder : selected) {
            Enchantment enchantment = holder.value();
            int min = Math.max(1, enchantment.getMinLevel());
            int max = Math.max(min, enchantment.getMaxLevel());
            int range = max - min + 1;
            int base = min + Math.min(random.nextInt(range), random.nextInt(range));
            int level = Math.min(MAX_SAFE_BOOK_ENCHANTMENT_LEVEL, base + levelBonus + rarityBonus);
            stored.set(holder, level);
        }
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        book.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
        return book;
    }

    private static boolean supportsTarget(Enchantment enchantment, BookTarget target) {
        for (Item item : targetItems(target)) {
            if (enchantment.isSupportedItem(new ItemStack(item))) return true;
        }
        return false;
    }

    private static List<Item> targetItems(BookTarget target) {
        return switch (target) {
            case ARMOR -> List.of(Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE,
                    Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS, Items.SHIELD);
            case WEAPON -> List.of(Items.DIAMOND_SWORD, Items.DIAMOND_AXE, Items.DIAMOND_PICKAXE,
                    Items.DIAMOND_SHOVEL, Items.DIAMOND_HOE, Items.MACE, Items.TRIDENT);
            case RANGED -> List.of(Items.BOW, Items.CROSSBOW, Items.TRIDENT);
        };
    }

    private static List<Holder.Reference<Enchantment>> weightedEnchantments(
            List<Holder.Reference<Enchantment>> candidates, int count, RandomSource random) {
        List<Holder.Reference<Enchantment>> pool = new ArrayList<>(candidates);
        List<Holder.Reference<Enchantment>> selected = new ArrayList<>();
        for (int i = 0; i < count && !pool.isEmpty(); i++) {
            int totalWeight = pool.stream().mapToInt(DungeonGenerator::enchantmentWeight).sum();
            if (totalWeight <= 0) break;
            int roll = random.nextInt(totalWeight);
            for (int index = 0; index < pool.size(); index++) {
                Holder.Reference<Enchantment> holder = pool.get(index);
                int weight = enchantmentWeight(holder);
                if (roll < weight) {
                    selected.add(holder);
                    pool.remove(index);
                    break;
                }
                roll -= weight;
            }
        }
        return selected;
    }

    private static int enchantmentWeight(Holder.Reference<Enchantment> holder) {
        int classWeight;
        if (holder.is(DUNGEON_LOOT_RELIC)) classWeight = 1;
        else if (holder.is(DUNGEON_LOOT_VERY_RARE)) classWeight = 6;
        else if (holder.is(DUNGEON_LOOT_RARE)) classWeight = 18;
        else if (holder.is(DUNGEON_LOOT_UNCOMMON) || holder.is(VANILLA_TREASURE_ENCHANTMENTS)) classWeight = 45;
        else if (holder.is(DUNGEON_LOOT_COMMON)) classWeight = 100;
        else classWeight = 100;
        int authoredModifier = Math.max(1, holder.value().definition().weight());
        return classWeight * authoredModifier;
    }

    private static List<Holder.Reference<Enchantment>> eligibleEnchantments(ServerLevel level) {
        return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).listElements()
                .filter(holder -> holder.unwrapKey().map(key -> {
                    String namespace = key.identifier().getNamespace();
                    return namespace.equals("minecraft") || namespace.equals(ArcaneVault.MOD_ID);
                }).orElse(false))
                .filter(holder -> !holder.is(QUEST_GATED_ENCHANTMENTS))
                .toList();
    }

    private static int effectiveLevelForGroup(ServerLevel level, BlockPos origin) {
        double centerX = origin.getX() + LARGE_SIZE / 2.0D;
        double centerZ = origin.getZ() + LARGE_SIZE / 2.0D;
        ServerPlayer nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator()) continue;
            double dx = player.getX() - centerX;
            double dz = player.getZ() - centerZ;
            double distance = dx * dx + dz * dz;
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = player;
            }
        }
        return nearest == null ? 1 : DungeonMobService.levelForDepth(DungeonProgressionService.getDepth(nearest));
    }

    private static long mix64(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    static int fillContainerForGameTest(ServerLevel level, Container container, BlockPos pos, RandomSource random,
                                        int effectiveLevel, String rarity, double bookRoll, double karshaRoll) {
        return fillContainerWithRolls(level, container, pos, random, eligibleEnchantments(level), effectiveLevel,
                DungeonMobService.Rarity.valueOf(rarity.toUpperCase(java.util.Locale.ROOT)), bookRoll, karshaRoll);
    }
    static int fillContainerForGameTest(ServerLevel level, Container container, RandomSource random) {
        return fillContainerForGameTest(level, container, BlockPos.ZERO, random, 1, "COMMON",
                random.nextDouble(), random.nextDouble());
    }
    static int qualityIndexForLootScoreForGameTest(double score) { return qualityIndexForLootScore(score); }
    static double bookAppearanceChanceForGameTest(int level, String rarity) {
        return bookAppearanceChance(DungeonMobService.lootScore(level,
                DungeonMobService.Rarity.valueOf(rarity.toUpperCase(java.util.Locale.ROOT))));
    }
    static int bookEnchantmentCountForGameTest(int level, String rarity, double roll) {
        return bookEnchantmentCount(DungeonMobService.lootScore(level,
                DungeonMobService.Rarity.valueOf(rarity.toUpperCase(java.util.Locale.ROOT))), roll);
    }
    static boolean containsQuestGatedBookEnchantmentsForGameTest(ItemStack book) {
        return book.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY)
                .keySet().stream().anyMatch(holder -> holder.is(QUEST_GATED_ENCHANTMENTS));
    }
    static boolean bookEnchantmentsAreTargetCompatibleForGameTest(ItemStack book) {
        var enchantments = book.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).keySet();
        return java.util.Arrays.stream(BookTarget.values())
                .anyMatch(target -> enchantments.stream().allMatch(holder -> supportsTarget(holder.value(), target)));
    }
    static List<String> smallRoomNamesForGameTest() { return SMALL_ROOMS.stream().map(RoomOption::path).toList(); }
    static List<String> verticalRoomNamesForGameTest() { return VERTICAL_SMALL_ROOMS.stream().map(RoomOption::path).toList(); }
    static List<String> largeRoomNamesForGameTest() { return LARGE_ROOMS.stream().map(RoomOption::path).toList(); }
    static boolean verticalRoomTemplatesAreRegisteredWithZeroWeightForGameTest() {
        return VERTICAL_SMALL_ROOMS.size() == 1 && VERTICAL_SMALL_ROOMS.stream().allMatch(room -> room.weight() == 0
                && smallRoomVariants("arch_room").contains(room.path()));
    }
    private static boolean isVerticalSmallRoom(String name) {
        return VERTICAL_SMALL_ROOMS.stream().anyMatch(room -> room.path().equals(name));
    }
    static List<String> smallRoomVariantsForGameTest(String category) { return smallRoomVariants(category); }
    static List<String> largeRoomVariantsForGameTest(String category) { return largeRoomVariants(category); }
    static String chooseSmallRoomVariantForGameTest(String category, RandomSource random) {
        return chooseSmallRoomVariant(category, random);
    }
    static String chooseLargeRoomVariantForGameTest(String category, RandomSource random) {
        return chooseLargeRoomVariant(category, random);
    }
    static double smallRoomVariantChancePercentForGameTest(String roomName) {
        for (RoomOption category : SMALL_ROOMS) {
            List<String> variants = smallRoomVariants(category.path());
            if (category.weight() > 0 && variants.contains(roomName)) return category.weight() / (double) variants.size();
        }
        return 0.0D;
    }
    static double largeRoomVariantChancePercentForGameTest(String roomName) {
        int total = LARGE_ROOMS.stream().mapToInt(RoomOption::weight).sum();
        for (RoomOption category : LARGE_ROOMS) {
            List<String> variants = largeRoomVariants(category.path());
            if (category.weight() > 0 && variants.contains(roomName)) {
                return LARGE_ROOM_CHANCE * 100.0D * category.weight() / total / variants.size();
            }
        }
        return 0.0D;
    }
    static int roomChancePercentForGameTest(String roomName) {
        for (RoomOption option : SMALL_ROOMS) if (option.path().equals(roomName)) return option.weight();
        for (RoomOption option : VERTICAL_SMALL_ROOMS) if (option.path().equals(roomName)) return option.weight();
        int largeWeightTotal = LARGE_ROOMS.stream().mapToInt(RoomOption::weight).sum();
        for (RoomOption option : LARGE_ROOMS) if (option.path().equals(roomName)) {
            return largeWeightTotal == 0 ? 0 : Math.round(LARGE_ROOM_CHANCE * 100.0F * option.weight() / largeWeightTotal);
        }
        return -1;
    }
    static int totalRoomChancePercentForGameTest() {
        return SMALL_ROOMS.stream().mapToInt(RoomOption::weight).sum()
                + VERTICAL_SMALL_ROOMS.stream().mapToInt(RoomOption::weight).sum()
                + Math.round(LARGE_ROOM_CHANCE * 100.0F);
    }
}