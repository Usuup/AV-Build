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
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Deterministic unbounded 9-block Dungeon grid. All world mutation is tick-budgeted by GroupBuilder. */
public final class DungeonGenerator {
    public static final int CELL_SIZE = 9;
    public static final int ROOM_HEIGHT = 9;
    public static final int LARGE_SIZE = 18;
    public static final float LARGE_ROOM_CHANCE = 0.02F;
    private static final long MOB_SPAWN_SALT = 0x4D4F42535041574EL;
    public static final BlockPos GRID_ORIGIN = new BlockPos(0, 63, 0);
    private static final long GRID_SALT = 0x415243414E45564CL;
    private static final int CLEAR_BLOCKS_PER_STEP = LARGE_SIZE * LARGE_SIZE * ROOM_HEIGHT;
    private static final int LOOT_POSITIONS_PER_STEP = LARGE_SIZE * LARGE_SIZE * ROOM_HEIGHT;
    private static final int ENTITY_DISCARDS_PER_STEP = 64;
    private static final int MAX_SAFE_BOOK_ENCHANTMENT_LEVEL = 255;
    private static final int SPAWN_TEMPLATE_VERSION = 2;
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
    // Weights are normalized across the 98% small-room share; the remaining 2% selects a Large Room group.
    private static final List<RoomOption> SMALL_ROOMS = List.of(
            new RoomOption("land", 50), new RoomOption("building", 30), new RoomOption("decoration", 20)
    );
    private static final List<RoomOption> LARGE_ROOMS = List.of(
            new RoomOption("area", 1), new RoomOption("building", 1)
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
        private enum Phase { CLEAR_ENTITIES, CLEAR_BLOCKS, CLEAR_DROPPED_ENTITIES, SELECT, PLACE_TEMPLATE, BLEND_LAND_TRANSITIONS, SPAWN_MOBS, LOOT, FINALIZE, DONE, ABORTED }
        private static final class TemplatePlan {
            final StructureTemplate template;
            final BlockPos origin;
            final boolean spawnMobs;
            final Rotation rotation;
            final String category;
            final String templateName;
            final int cellX;
            final int cellZ;
            final int cellsWide;
            final int cellsDeep;

            TemplatePlan(StructureTemplate template, BlockPos origin, boolean spawnMobs, Rotation rotation,
                         String category, String templateName, int cellX, int cellZ, int cellsWide, int cellsDeep) {
                this.template = template;
                this.origin = origin;
                this.spawnMobs = spawnMobs;
                this.rotation = rotation;
                this.category = category;
                this.templateName = templateName;
                this.cellX = cellX;
                this.cellZ = cellZ;
                this.cellsWide = cellsWide;
                this.cellsDeep = cellsDeep;
            }
        }

        private record RoomCandidate(String name, int weight) { }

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
        private final AABB dropEntityArea;
        private final Set<UUID> preservedSafeAreaEntities = new HashSet<>();
        private final List<TemplatePlan> plans = new ArrayList<>();
        private final List<Holder.Reference<Enchantment>> eligibleEnchantments;
        private Phase phase = Phase.CLEAR_ENTITIES;
        private int entityIndex;
        private int blockIndex;
        private final int clearHeight;
        private int generatedHeight = ROOM_HEIGHT;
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
            this.effectiveLevel = effectiveLevelForGroup(level, origin);
            this.random = RandomSource.create(seed);
            this.mobRandom = RandomSource.create(mix64(seed ^ MOB_SPAWN_SALT));
            this.clearHeight = DungeonSavedData.get(level).groupHeight(anchorX, anchorZ);
            BlockPos max = origin.offset(LARGE_SIZE - 1, clearHeight - 1, LARGE_SIZE - 1);
            this.dropEntityArea = new AABB(origin.getX(), level.getMinY(), origin.getZ(),
                    max.getX() + 1.0D, level.getMaxY() + 1.0D, max.getZ() + 1.0D);
            for (Entity entity : level.getEntities((Entity) null, dropEntityArea,
                    candidate -> !(candidate instanceof Player)
                            && DungeonSafeAreaService.isInsideSafeArea(level, candidate.blockPosition()))) {
                preservedSafeAreaEntities.add(entity.getUUID());
            }
            this.entities = new ArrayList<>(level.getEntities((Entity) null,
                    new AABB(origin.getX(), origin.getY(), origin.getZ(),
                            max.getX() + 1.0D, max.getY() + 1.0D, max.getZ() + 1.0D),
                    entity -> !(entity instanceof Player)
                            && !preservedSafeAreaEntities.contains(entity.getUUID())));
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
                        if ((DungeonSavedData.get(level).isSpawnRoomInitialized() && isStaticSpawnRoomPosition(pos))
                                || DungeonSafeAreaService.isInsideSafeArea(level, pos)) continue;
                        BlockEntity be = level.getBlockEntity(pos);
                        if (be instanceof Container container) container.clearContent();
                        if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    }
                    if (blockIndex >= clearPositions) phase = Phase.CLEAR_DROPPED_ENTITIES;
                }
                case CLEAR_DROPPED_ENTITIES -> clearDroppedEntities();
                case SELECT -> selectTemplates();
                case PLACE_TEMPLATE -> placeTemplateBlocks();
                case BLEND_LAND_TRANSITIONS -> blendLandTransitions();
                case SPAWN_MOBS -> populateRoomMobs();
                case LOOT -> populateLoot();
                case FINALIZE -> {
                    DungeonSavedData state = DungeonSavedData.get(level);
                    // The owning queue validates its sessionId before every step and discards stale builders.
                    for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++)
                        state.stampCell(anchorX + dx, anchorZ + dz, generatedHeight);
                    DungeonStructureSavedData structureData = DungeonStructureSavedData.get(level);
                    for (TemplatePlan plan : plans) {
                        for (int dx = 0; dx < plan.cellsWide; dx++) for (int dz = 0; dz < plan.cellsDeep; dz++) {
                            structureData.setCellTemplate(level, plan.cellX + dx, plan.cellZ + dz,
                                    plan.category, plan.templateName);
                        }
                        structureData.markTemplateUsed(level, plan.templateName);
                    }
                    phase = Phase.DONE;
                    return true;
                }
                default -> { }
            }
            return phase == Phase.DONE;
        }

        private void clearDroppedEntities() {
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, dropEntityArea,
                    item -> !preservedSafeAreaEntities.contains(item.getUUID()));
            int end = Math.min(drops.size(), ENTITY_DISCARDS_PER_STEP);
            for (int i = 0; i < end; i++) drops.get(i).discard();
            if (drops.size() <= ENTITY_DISCARDS_PER_STEP) phase = Phase.SELECT;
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

            large = !touchesSpawnCore(anchorX, anchorZ)
                    && !DungeonSafeAreaService.intersectsGroup(level, anchorX, anchorZ)
                    && random.nextFloat() < LARGE_ROOM_CHANCE;
            if (large) {
                String largeCategory = chooseRoom(LARGE_ROOMS, random);
                String room = chooseConfiguredRoomVariant(manager, largeCategory, random, anchorX, anchorZ, 2, 2);
                if (room == null) {
                    large = false;
                } else {
                    addPlan(manager, roomId("18x9x18", room), origin, LARGE_SIZE, true, randomRotation(random),
                            largeCategory, room, anchorX, anchorZ, 2, 2);
                }
            }

            if (!large) {
                for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) {
                    int x = anchorX + dx, z = anchorZ + dz;
                    long cellSeed = mix64(DungeonSavedData.get(level).sessionSeed() ^ GRID_SALT
                            ^ ((long) x * 0x9E3779B97F4A7C15L)
                            ^ ((long) z * 0xC2B2AE3D27D4EB4FL));
                    RandomSource cellRandom = RandomSource.create(cellSeed);
                    if (state.isPermanentSpawnCell(x, z) || DungeonSafeAreaService.isGridCellProtected(level, x, z)) continue;

                    String category = chooseRoom(SMALL_ROOMS, cellRandom);
                    String room = chooseConfiguredRoomVariant(manager, category, cellRandom, x, z, 1, 1);
                    if (room == null) {
                        // A restricted building slot becomes open land or decoration instead of another building.
                        category = chooseRoom(List.of(new RoomOption("land", 50), new RoomOption("decoration", 20)),
                                cellRandom);
                        room = chooseConfiguredRoomVariant(manager, category, cellRandom, x, z, 1, 1);
                    }
                    if (room == null) {
                        category = "land";
                        room = chooseConfiguredRoomVariant(manager, category, cellRandom, x, z, 1, 1);
                    }
                    if (room == null) {
                        ArcaneVault.LOGGER.warn("No valid UnboundDungeon template is available for cell ({}, {}).", x, z);
                        phase = Phase.ABORTED;
                        return;
                    }

                    String folder = room.startsWith("9x27x9_") ? "9x27x9" : "9x9x9";
                    addPlan(manager, roomId(folder, room), cellOrigin(GRID_ORIGIN, x, z), CELL_SIZE, true,
                            randomRotation(cellRandom), category, room, x, z, 1, 1);
                }
            }

            int expectedPlans = large ? 1 : 0;
            if (!large) {
                for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) {
                    if (!state.isPermanentSpawnCell(anchorX + dx, anchorZ + dz)
                            && !DungeonSafeAreaService.isGridCellProtected(level, anchorX + dx, anchorZ + dz)) expectedPlans++;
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

        private String chooseConfiguredRoomVariant(StructureTemplateManager manager, String category,
                                                   RandomSource source, int cellX, int cellZ,
                                                   int cellsWide, int cellsDeep) {
            List<String> variants = DungeonSpawnRuleManager.templatesForCategory(level, category,
                    cellsWide * CELL_SIZE, cellsDeep * CELL_SIZE);
            List<RoomCandidate> candidates = new ArrayList<>();
            DungeonStructureSavedData structureData = DungeonStructureSavedData.get(level);
            for (String name : variants) {
                DungeonSpawnRuleManager.SpawnRule rule = DungeonSpawnRuleManager.get(level, name);
                if (rule == null || !rule.category().equals(category) || !rule.allowsDepth(effectiveLevel)) continue;
                if (!DungeonSpawnRuleManager.terrainSatisfied(level, cellX, cellZ, rule.terrainRequirement())) continue;
                if (!DungeonSpawnRuleManager.specialConditionsSatisfied(level, cellX, cellZ, rule.specialConditions())) continue;
                if (!structureData.canUseTemplate(level, name, rule.cooldownTicks())) continue;

                String folder = name.startsWith("18x9x18_") ? "18x9x18"
                        : name.startsWith("9x27x9_") ? "9x27x9" : "9x9x9";
                StructureTemplate template = manager.get(roomId(folder, name)).orElse(null);
                if (template == null || !rule.allowsSpace(template.getSize())) continue;

                DungeonSpawnRuleManager.NearbyRestriction restriction = rule.nearbyRestriction();
                if (restriction != null && hasNearbyCategory(restriction.category(), restriction.distance(),
                        cellX, cellZ, cellsWide, cellsDeep)) continue;
                if (!rule.groupSpawn() && hasNearbyTemplate(name, 1, cellX, cellZ, cellsWide, cellsDeep)) continue;
                candidates.add(new RoomCandidate(name, rule.weight()));
            }
            if (candidates.isEmpty()) return null;
            int totalWeight = candidates.stream().mapToInt(RoomCandidate::weight).sum();
            int roll = source.nextInt(totalWeight);
            for (RoomCandidate candidate : candidates) {
                if (roll < candidate.weight()) return candidate.name();
                roll -= candidate.weight();
            }
            return candidates.get(candidates.size() - 1).name();
        }

        private boolean hasNearbyCategory(String category, int distance, int cellX, int cellZ,
                                          int cellsWide, int cellsDeep) {
            for (int x = cellX - distance; x <= cellX + cellsWide - 1 + distance; x++) {
                for (int z = cellZ - distance; z <= cellZ + cellsDeep - 1 + distance; z++) {
                    if (x >= cellX && x < cellX + cellsWide && z >= cellZ && z < cellZ + cellsDeep) continue;
                    TemplatePlan planned = plannedCell(x, z);
                    if (planned != null && planned.category.equals(category)) return true;
                    DungeonStructureSavedData.CellTemplate existing =
                            DungeonStructureSavedData.get(level).getCellTemplate(level, x, z);
                    if (existing != null && existing.category().equals(category)) return true;
                }
            }
            return false;
        }

        private boolean hasNearbyTemplate(String templateName, int distance, int cellX, int cellZ,
                                          int cellsWide, int cellsDeep) {
            for (int x = cellX - distance; x <= cellX + cellsWide - 1 + distance; x++) {
                for (int z = cellZ - distance; z <= cellZ + cellsDeep - 1 + distance; z++) {
                    if (x >= cellX && x < cellX + cellsWide && z >= cellZ && z < cellZ + cellsDeep) continue;
                    TemplatePlan planned = plannedCell(x, z);
                    if (planned != null && planned.templateName.equals(templateName)) return true;
                    DungeonStructureSavedData.CellTemplate existing =
                            DungeonStructureSavedData.get(level).getCellTemplate(level, x, z);
                    if (existing != null && existing.templateId().equals(templateName)) return true;
                }
            }
            return false;
        }

        private TemplatePlan plannedCell(int cellX, int cellZ) {
            for (TemplatePlan plan : plans) {
                if (cellX >= plan.cellX && cellX < plan.cellX + plan.cellsWide
                        && cellZ >= plan.cellZ && cellZ < plan.cellZ + plan.cellsDeep) return plan;
            }
            return null;
        }
        private void addPlan(StructureTemplateManager manager, Identifier id, BlockPos at, int expectedWidth,
                             boolean spawnMobs, Rotation rotation, String category, String templateName,
                             int cellX, int cellZ, int cellsWide, int cellsDeep) {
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
            plans.add(new TemplatePlan(template, at, spawnMobs, rotation, category, templateName,
                    cellX, cellZ, cellsWide, cellsDeep));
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
            if (planIndex >= plans.size()) phase = Phase.BLEND_LAND_TRANSITIONS;
        }

        private void blendLandTransitions() {
            Map<Long, TemplatePlan> currentCells = new HashMap<>();
            for (TemplatePlan plan : plans) {
                for (int dx = 0; dx < plan.cellsWide; dx++) for (int dz = 0; dz < plan.cellsDeep; dz++) {
                    currentCells.put(DungeonSavedData.packCell(plan.cellX + dx, plan.cellZ + dz), plan);
                }
            }

            for (TemplatePlan plan : plans) {
                if (!plan.category.equals("land")) continue;
                String material = landMaterialFromTemplate(plan.templateName);
                if (material == null) continue;
                for (int dx = 0; dx < plan.cellsWide; dx++) for (int dz = 0; dz < plan.cellsDeep; dz++) {
                    int cellX = plan.cellX + dx, cellZ = plan.cellZ + dz;
                    for (int[] offset : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                        int neighborX = cellX + offset[0], neighborZ = cellZ + offset[1];
                        TemplatePlan neighborPlan = currentCells.get(DungeonSavedData.packCell(neighborX, neighborZ));
                        String neighborMaterial = null;
                        if (neighborPlan != null) {
                            if (!neighborPlan.category.equals("land")) continue;
                            if (cellX > neighborX || (cellX == neighborX && cellZ > neighborZ)) continue;
                            neighborMaterial = landMaterialFromTemplate(neighborPlan.templateName);
                        } else {
                            DungeonStructureSavedData.CellTemplate existing =
                                    DungeonStructureSavedData.get(level).getCellTemplate(level, neighborX, neighborZ);
                            if (existing == null || !existing.category().equals("land")) continue;
                            neighborMaterial = landMaterialFromTemplate(existing.templateId());
                        }
                        if (neighborMaterial != null && !neighborMaterial.equals(material)) {
                            blendLandBoundary(level, cellX, cellZ, neighborX, neighborZ, material, neighborMaterial);
                        }
                    }
                }
            }
            phase = Phase.SPAWN_MOBS;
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
    private static void clearSpawnFootprint(ServerLevel level, BlockPos origin) {
        for (int x = 0; x < 27; x++) for (int y = 0; y < ROOM_HEIGHT; y++) for (int z = 0; z < 27; z++) {
            BlockPos pos = origin.offset(x, y, z);
            if (level.getBlockState(pos).isAir()) continue;
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof Container container) clearContainerContents(container);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /** Places or upgrades the permanent owner-authored 27x9x27 Spawn template. */
    public static boolean ensureStaticSpawnRoom(ServerLevel level) {
        DungeonSavedData saved = DungeonSavedData.get(level);
        BlockPos spawnOrigin = new BlockPos(-13, GRID_ORIGIN.getY(), -13);
        if (saved.isSpawnRoomInitialized() && saved.isSpawnTemplateV2()) {
            sanitizeRoomFootprint(level, spawnOrigin, 27, ROOM_HEIGHT, 27);
            return true;
        }
        StructureTemplate template = level.getServer().getStructureTemplateManager()
                .get(roomId("27x9x27", "27x9x27_building_spawn1")).orElse(null);
        if (template == null || template.getSize().getX() != 27 || template.getSize().getY() != 9
                || template.getSize().getZ() != 27 || !allTemplateChunksLoaded(level, spawnOrigin, 27, 27)) return false;
        if (saved.isSpawnRoomInitialized() || saved.isLegacySpawnRoomInitialized()) {
            clearSpawnFootprint(level, spawnOrigin);
        }
        if (!template.placeInWorld(level, spawnOrigin, spawnOrigin,
                new StructurePlaceSettings().setIgnoreEntities(true), level.getRandom(), 2)) return false;
        saved.markSpawnRoomInitialized();
        saved.markSpawnTemplateVersion(SPAWN_TEMPLATE_VERSION);
        sanitizeRoomFootprint(level, spawnOrigin, 27, ROOM_HEIGHT, 27);
        return true;
    }

    public static boolean isStaticSpawnRoomCell(int cellX, int cellZ) {
        return cellX >= -1 && cellX <= 1 && cellZ >= -1 && cellZ <= 1;
    }

    private static boolean allTemplateChunksLoaded(ServerLevel level, BlockPos origin, int width, int depth) {
        int minChunkX = Math.floorDiv(origin.getX(), 16), maxChunkX = Math.floorDiv(origin.getX() + width - 1, 16);
        int minChunkZ = Math.floorDiv(origin.getZ(), 16), maxChunkZ = Math.floorDiv(origin.getZ() + depth - 1, 16);
        for (int x = minChunkX; x <= maxChunkX; x++) for (int z = minChunkZ; z <= maxChunkZ; z++)
            if (!level.hasChunkAt(new BlockPos(x * 16, origin.getY(), z * 16))) return false;
        return true;
    }

    static boolean placeStaticSpawnRoomAtForGameTest(ServerLevel level, BlockPos origin) {
        StructureTemplate template = level.getServer().getStructureTemplateManager()
                .get(roomId("27x9x27", "27x9x27_building_spawn1")).orElse(null);
        if (template == null || template.getSize().getX() != 27 || template.getSize().getY() != 9
                || template.getSize().getZ() != 27) return false;
        return template.placeInWorld(level, origin, origin,
                new StructurePlaceSettings().setIgnoreEntities(true), level.getRandom(), 2);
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
                entity -> entity.getItem().is(Items.SOUL_LANTERN) || entity.getItem().is(Items.SPRUCE_DOOR)
                        || entity.getItem().is(Items.LADDER))) {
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
            case "land" -> List.of(
                    "9x9x9_land_deepslate1", "9x9x9_land_deepslate2", "9x9x9_land_deepslate3", "9x9x9_land_deepslate4",
                    "9x9x9_land_grass1", "9x9x9_land_grass2", "9x9x9_land_grass3", "9x9x9_land_grass4",
                    "9x9x9_land_dirt1", "9x9x9_land_dirt2", "9x9x9_land_dirt3", "9x9x9_land_dirt4",
                    "9x9x9_land_coarse_dirt1", "9x9x9_land_coarse_dirt2", "9x9x9_land_coarse_dirt3", "9x9x9_land_coarse_dirt4",
                    "9x9x9_land_rooted_dirt1", "9x9x9_land_rooted_dirt2", "9x9x9_land_rooted_dirt3", "9x9x9_land_rooted_dirt4");
            case "building" -> List.of("9x9x9_building_arch1", "9x9x9_building_house1",
                    "9x9x9_building_pillar1", "9x9x9_building_supply1", "9x9x9_building_supply2",
                    "9x9x9_building_supply3", "9x27x9_building_tower1", "9x9x9_building_well1");
            case "decoration" -> List.of("9x9x9_decoration_tree1");
            default -> List.of();
        };
    }

    private static String landMaterialFromTemplate(String templateName) {
        if (templateName == null) return null;
        for (String material : List.of("deepslate", "grass", "dirt", "coarse_dirt", "rooted_dirt")) {
            if (templateName.contains("_land_" + material)) return material;
        }
        return null;
    }

    private static net.minecraft.world.level.block.Block landMaterialBlock(String material) {
        return switch (material) {
            case "deepslate" -> Blocks.DEEPSLATE;
            case "grass" -> Blocks.GRASS_BLOCK;
            case "dirt" -> Blocks.DIRT;
            case "coarse_dirt" -> Blocks.COARSE_DIRT;
            case "rooted_dirt" -> Blocks.ROOTED_DIRT;
            default -> Blocks.AIR;
        };
    }

    private static boolean matchesLandMaterial(net.minecraft.world.level.block.state.BlockState state, String material) {
        return switch (material) {
            case "deepslate" -> state.is(Blocks.DEEPSLATE) || state.is(Blocks.COBBLED_DEEPSLATE)
                    || state.is(Blocks.DEEPSLATE_BRICKS) || state.is(Blocks.CRACKED_DEEPSLATE_BRICKS);
            case "grass" -> state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT);
            case "dirt" -> state.is(Blocks.DIRT) || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.GRAVEL)
                    || state.is(Blocks.ROOTED_DIRT);
            case "coarse_dirt" -> state.is(Blocks.COARSE_DIRT) || state.is(Blocks.GRAVEL);
            case "rooted_dirt" -> state.is(Blocks.ROOTED_DIRT) || state.is(Blocks.DIRT) || state.is(Blocks.MOSS_BLOCK);
            default -> false;
        };
    }

    private static net.minecraft.world.level.block.Block transitionBlock(String materialA, String materialB) {
        if (materialA.equals("deepslate") || materialB.equals("deepslate")) return Blocks.GRAVEL;
        if (materialA.equals("rooted_dirt") || materialB.equals("rooted_dirt")) return Blocks.ROOTED_DIRT;
        return Blocks.COARSE_DIRT;
    }

    private static void blendLandBoundary(ServerLevel level, int cellAX, int cellAZ, int cellBX, int cellBZ,
                                          String materialA, String materialB) {
        int dx = cellBX - cellAX, dz = cellBZ - cellAZ;
        if (Math.abs(dx) + Math.abs(dz) != 1 || materialA.equals(materialB)) return;
        if (dx < 0 || dz < 0) {
            int swapX = cellAX, swapZ = cellAZ;
            cellAX = cellBX; cellAZ = cellBZ;
            cellBX = swapX; cellBZ = swapZ;
            String swapMaterial = materialA;
            materialA = materialB;
            materialB = swapMaterial;
            dx = cellBX - cellAX;
            dz = cellBZ - cellAZ;
        }
        BlockPos originA = cellOrigin(GRID_ORIGIN, cellAX, cellAZ);
        BlockPos originB = cellOrigin(GRID_ORIGIN, cellBX, cellBZ);
        net.minecraft.world.level.block.Block baseA = landMaterialBlock(materialA);
        net.minecraft.world.level.block.Block baseB = landMaterialBlock(materialB);
        net.minecraft.world.level.block.Block bridge = transitionBlock(materialA, materialB);
        for (int i = 0; i < CELL_SIZE; i++) {
            BlockPos posA = dx == 1 ? originA.offset(CELL_SIZE - 1, 0, i) : originA.offset(i, 0, CELL_SIZE - 1);
            BlockPos posB = dx == 1 ? originB.offset(0, 0, i) : originB.offset(i, 0, 0);
            long seed = mix64(((long) posA.getX() << 32) ^ (posA.getZ() & 0xffffffffL) ^ (long) i * 0x9E3779B97F4A7C15L);
            long rollA = Math.floorMod(seed, 8L);
            long rollB = Math.floorMod(mix64(seed ^ 0x6A09E667F3BCC909L), 8L);
            var stateA = level.getBlockState(posA);
            if (matchesLandMaterial(stateA, materialA)) {
                if (rollA <= 1L) level.setBlock(posA, bridge.defaultBlockState(), 2);
                else if (rollA == 2L) level.setBlock(posA, baseB.defaultBlockState(), 2);
            }
            var stateB = level.getBlockState(posB);
            if (matchesLandMaterial(stateB, materialB)) {
                if (rollB <= 1L) level.setBlock(posB, bridge.defaultBlockState(), 2);
                else if (rollB == 2L) level.setBlock(posB, baseA.defaultBlockState(), 2);
            }
        }
    }

    static void blendLandBoundaryForGameTest(ServerLevel level, int cellAX, int cellAZ, int cellBX, int cellBZ,
                                             String materialA, String materialB) {
        blendLandBoundary(level, cellAX, cellAZ, cellBX, cellBZ, materialA, materialB);
    }

    private static List<String> largeRoomVariants(String category) {
        return switch (category) {
            case "area" -> List.of("18x9x18_area_meeting1");
            case "building" -> List.of("18x9x18_building_execution1", "18x9x18_building_market1");
            default -> List.of();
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

    private static void clearContainerContents(Container container) {
        for (int slot = 0; slot < container.getContainerSize(); slot++) container.setItem(slot, ItemStack.EMPTY);
        container.setChanged();
    }

    private static int fillContainer(ServerLevel level, Container container, BlockPos pos, RandomSource random,
                                      List<Holder.Reference<Enchantment>> eligible, int effectiveLevel) {
        clearContainerContents(container);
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
        clearContainerContents(container);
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
    static List<String> smallRoomNamesForGameTest() {
        return SMALL_ROOMS.stream().flatMap(option -> smallRoomVariants(option.path()).stream()).toList();
    }
    static List<String> largeRoomNamesForGameTest() {
        return LARGE_ROOMS.stream().flatMap(option -> largeRoomVariants(option.path()).stream()).toList();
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
            if (category.weight() > 0 && variants.contains(roomName))
                return roomChancePercentForGameTest(category.path()) / (double) variants.size();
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
        int total = SMALL_ROOMS.stream().mapToInt(RoomOption::weight).sum();
        for (RoomOption option : SMALL_ROOMS) if (option.path().equals(roomName))
            return Math.round((100.0F - LARGE_ROOM_CHANCE * 100.0F) * option.weight() / total);
        return -1;
    }
    static int largeRoomChancePercentForGameTest(String category) {
        int total = LARGE_ROOMS.stream().mapToInt(RoomOption::weight).sum();
        for (RoomOption option : LARGE_ROOMS) if (option.path().equals(category))
            return total == 0 ? 0 : Math.round(LARGE_ROOM_CHANCE * 100.0F * option.weight() / total);
        return -1;
    }
    static int totalRoomChancePercentForGameTest() {
        int total = SMALL_ROOMS.stream().mapToInt(RoomOption::weight).sum();
        int smallTotal = SMALL_ROOMS.stream().mapToInt(option ->
                Math.round((100.0F - LARGE_ROOM_CHANCE * 100.0F) * option.weight() / total)).sum();
        return smallTotal + Math.round(LARGE_ROOM_CHANCE * 100.0F);
    }
}