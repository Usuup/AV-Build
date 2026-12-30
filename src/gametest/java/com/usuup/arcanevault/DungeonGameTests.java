package com.usuup.arcanevault;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffects;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import java.util.Set;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.presets.WorldPreset;

/** Runtime coverage for Dungeon dimensions, templates, queue behavior and staged generation. */
public final class DungeonGameTests {
    @GameTest
    public void dungeonDimensionIsRegisteredInTheNormalWorldPreset(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        ResourceKey<LevelStem> stemKey = ResourceKey.create(Registries.LEVEL_STEM,
                Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon"));
        ResourceKey<DimensionType> typeKey = ResourceKey.create(Registries.DIMENSION_TYPE,
                Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon"));
        helper.assertTrue(server.registryAccess().lookupOrThrow(Registries.DIMENSION_TYPE).containsKey(typeKey),
                "The custom Dungeon DimensionType must be loaded from the always-enabled dimensions data pack.");
        WorldPreset normalPreset = server.registryAccess().lookupOrThrow(Registries.WORLD_PRESET).getValue(
                ResourceKey.create(Registries.WORLD_PRESET, Identifier.fromNamespaceAndPath("minecraft", "normal")));
        helper.assertTrue(normalPreset != null, "The vanilla normal world preset must be available.");
        helper.assertTrue(normalPreset.createWorldDimensions().dimensions().containsKey(stemKey),
                "The normal world preset must include arcanevault:dungeon.");
        helper.assertTrue(DungeonDimensions.DUNGEON.identifier().equals(
                        Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon")),
                "The Dungeon ResourceKey must use the stable arcanevault:dungeon identifier.");
        helper.succeed();
    }

    @GameTest
    public void dungeonDeathWaitsForRespawnGraceBeforeStartingOrphanCleanup(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonSavedData.get(level).setSessionOccupied(true);
        long grace = DungeonSessionService.emptySessionGraceTicksForGameTest();
        DungeonSessionService.reconcileOccupancyForGameTest(level, 0, 100L);
        helper.assertTrue(!DungeonResetService.isResettingForGameTest(level),
                "The session must not reset immediately while death/respawn resolves.");
        DungeonSessionService.reconcileOccupancyForGameTest(level, 1, 101L);
        helper.assertTrue(!DungeonResetService.isResettingForGameTest(level),
                "A respawned player cancels the pending cleanup.");
        DungeonSessionService.reconcileOccupancyForGameTest(level, 0, 102L);
        DungeonSessionService.reconcileOccupancyForGameTest(level, 0, 102L + grace);
        helper.assertTrue(DungeonResetService.isResettingForGameTest(level),
                "An abandoned session starts background cleanup after the grace period.");
        DungeonResetService.tickForGameTest(level.getServer());
        helper.assertTrue(!DungeonResetService.isResettingForGameTest(level),
                "An empty orphan cleanup must finish and release its reset state.");
        helper.succeed();
    }

    @GameTest
    public void dungeonArrivalPlatformProvidesSafeTwoBlockHeadroom(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos feet = helper.absolutePos(new BlockPos(300, 64, 300));
        level.setBlock(feet.below(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(feet, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(feet.above(), Blocks.AIR.defaultBlockState(), 3);
        DungeonService.createArrivalPlatformForGameTest(level, feet);
        BlockPos safeSpawn = DungeonService.findSafeSpawnForGameTest(level, feet);
        helper.assertTrue(level.getBlockState(feet.below()).is(Blocks.POLISHED_BLACKSTONE_BRICKS),
                "A missing center floor must receive the temporary arrival platform.");
        helper.assertTrue(safeSpawn != null && safeSpawn.equals(feet),
                "The preferred spawn must be selected when it has support and two air blocks.");
        helper.assertTrue(level.getBlockState(feet).isAir() && level.getBlockState(feet.above()).isAir(),
                "The arrival platform must preserve two blocks of player headroom.");
        level.setBlock(feet.below(), Blocks.STONE.defaultBlockState(), 3);
        DungeonService.createArrivalPlatformForGameTest(level, feet);
        helper.assertTrue(level.getBlockState(feet.below()).is(Blocks.STONE),
                "An existing solid floor must never be overwritten.");
        helper.succeed();
    }

    @GameTest
    public void dungeonRoomTemplatesArePresentWithTheirAuthoredDimensions(GameTestHelper helper) {
        StructureTemplateManager manager = helper.getLevel().getServer().getStructureTemplateManager();
        for (String name : DungeonGenerator.smallRoomNamesForGameTest()) {
            String folder = name.startsWith("9x27x9_") ? "9x27x9" : "9x9x9";
            StructureTemplate template = manager.get(Identifier.fromNamespaceAndPath(
                    ArcaneVault.MOD_ID, "dungeon/" + folder + "/" + name)).orElse(null);
            helper.assertTrue(template != null, "Missing 9x9x9 Dungeon room template: " + name);
            Vec3i size = template.getSize();
            ArcaneVault.LOGGER.info("Dungeon NBT audit: {} size={}", name, size);
            helper.assertTrue(size.getX() == 9 && size.getZ() == 9 && size.getY() >= 9
                            && size.getY() <= 27 && size.getY() % 9 == 0,
                    "Unexpected dimensions for 9x9x9 Dungeon room: " + name + " size=" + size);
        }
        for (String name : DungeonGenerator.largeRoomNamesForGameTest()) {
            StructureTemplate template = manager.get(Identifier.fromNamespaceAndPath(
                    ArcaneVault.MOD_ID, "dungeon/18x9x18/" + name)).orElse(null);
            helper.assertTrue(template != null, "Missing 18x9x18 Dungeon room template: " + name);
            helper.assertTrue(template.getSize().getX() == 18 && template.getSize().getY() == 9
                            && template.getSize().getZ() == 18,
                    "Unexpected dimensions for 18x9x18 Dungeon room: " + name);
        }
        helper.assertTrue(DungeonGenerator.smallRoomNamesForGameTest().size()
                        + DungeonGenerator.largeRoomNamesForGameTest().size() == 32,
                "Every category variant must map to one owner-authored room NBT.");
        StructureTemplate spawn = manager.get(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,
                "dungeon/27x9x27/27x9x27_building_spawn1")).orElse(null);
        helper.assertTrue(spawn != null && spawn.getSize().equals(new Vec3i(27, 9, 27)),
                "The spawn template must be the owner's 27x9x27 building_spawn.");
        StructureTemplate pilar = manager.get(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,
                "dungeon/27x9x27/27x9x27_building_pilar1")).orElse(null);
        helper.assertTrue(pilar != null && pilar.getSize().equals(new Vec3i(27, 9, 27)),
                "The additional 27x9x27 building_pilar1 template must remain intact.");
        StructureTemplate safeArea = manager.get(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,
                "dungeon/27x9x27/27x9x27_building_safearea1")).orElse(null);
        helper.assertTrue(safeArea != null && safeArea.getSize().equals(new Vec3i(27, 9, 27)),
                "The Safe Area template must be the owner's 27x9x27 building_safearea.");
        StructureTemplate forest = manager.get(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,
                "dungeon/90x45x90/90x45x90_land_forest1")).orElse(null);
        helper.assertTrue(forest != null && forest.getSize().equals(new Vec3i(90, 45, 90)),
                "The large land_forest1 NBT must retain its 90x45x90 dimensions.");
        List<String> templateNames = new ArrayList<>();
        templateNames.addAll(DungeonGenerator.smallRoomNamesForGameTest());
        templateNames.addAll(DungeonGenerator.largeRoomNamesForGameTest());
        templateNames.addAll(List.of("27x9x27_building_spawn1", "27x9x27_building_safearea1",
                "27x9x27_building_pilar1", "90x45x90_land_forest1"));
        helper.assertTrue(templateNames.stream().allMatch(name ->
                        name.matches("\\d+x\\d+x\\d+_(?:land|building|decoration|area)_[a-z0-9_]+\\d+")),
                "Every UnboundDungeon NBT filename must follow numxnumxnum_type_nameNumber.");
        helper.assertTrue(!DungeonGenerator.smallRoomNamesForGameTest().contains("27x9x27_building_pilar1")
                        && !DungeonGenerator.largeRoomNamesForGameTest().contains("90x45x90_land_forest1"),
                "The reserved pilar and forest assets must remain outside the regular room pool; only the forest NBT is reserved for The Stranger encounter.");
        helper.succeed();
    }

    @GameTest
    public void dungeonSpawnRulesLoadPerTemplateAndRestrictCrowdedBuildings(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonSpawnRuleManager.SpawnRule grass = DungeonSpawnRuleManager.get(level, "9x9x9_land_grass1");
        DungeonSpawnRuleManager.SpawnRule rooted = DungeonSpawnRuleManager.get(level, "9x9x9_land_rooted_dirt4");
        DungeonSpawnRuleManager.SpawnRule market = DungeonSpawnRuleManager.get(level, "18x9x18_building_market1");
        helper.assertTrue(DungeonSpawnRuleManager.ruleCountForGameTest(level) >= 32,
                "Every regular generator NBT must have its own JSON spawn rule.");
        List<String> cachedLandVariants = DungeonSpawnRuleManager.templatesForCategory(level, "land", 9, 9);
        helper.assertTrue(cachedLandVariants == DungeonSpawnRuleManager.templatesForCategory(level, "land", 9, 9),
                "Category and footprint lookups must reuse the cached immutable variant list.");
        helper.assertTrue(grass != null && grass.category().equals("land")
                        && grass.weight() == 4 && grass.minDepth() == 1
                        && grass.allowsSpace(new Vec3i(9, 9, 9)) && grass.allowsDepth(1),
                "Common grass land must have its own weight, depth and exact footprint.");
        helper.assertTrue(rooted != null && rooted.minDepth() == 5
                        && rooted.terrainRequirement().contains("land_neighbor")
                        && !rooted.groupSpawn() && rooted.cooldownTicks() == 600,
                "Rare rooted dirt must require neighboring land, avoid adjacent copies and use a cooldown.");
        helper.assertTrue(market != null && market.category().equals("building")
                        && market.nearbyRestriction() != null
                        && market.nearbyRestriction().category().equals("building")
                        && market.nearbyRestriction().distance() == 1 && !market.groupSpawn()
                        && market.minDepth() == 4 && market.cooldownTicks() == 900,
                "Large loot buildings must avoid another building within one NBT cell.");
        helper.succeed();
    }

    @GameTest
    public void dungeonEveryJsonSpawnRuleResolvesToItsTemplate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructureTemplateManager manager = level.getServer().getStructureTemplateManager();
        List<String> configuredTemplates = DungeonSpawnRuleManager.templateNamesForGameTest(level);
        helper.assertTrue(configuredTemplates.size() >= 32,
                "The JSON rule registry must include all regular room templates.");
        for (String name : configuredTemplates) {
            String folder = name.startsWith("18x9x18_") ? "18x9x18"
                    : name.startsWith("9x27x9_") ? "9x27x9" : "9x9x9";
            StructureTemplate template = manager.get(Identifier.fromNamespaceAndPath(
                    ArcaneVault.MOD_ID, "dungeon/" + folder + "/" + name)).orElse(null);
            DungeonSpawnRuleManager.SpawnRule rule = DungeonSpawnRuleManager.get(level, name);
            helper.assertTrue(template != null && rule != null && rule.allowsSpace(template.getSize()),
                    "Every JSON spawn rule must resolve to an NBT with matching dimensions: " + name);
        }
        helper.succeed();
    }

    @GameTest
    public void dungeonLandMaterialTransitionsBlendAcrossAdjacentCells(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos landA = DungeonGenerator.cellOrigin(DungeonGenerator.GRID_ORIGIN, 0, 0);
        BlockPos landB = DungeonGenerator.cellOrigin(DungeonGenerator.GRID_ORIGIN, 1, 0);
        for (int i = 0; i < DungeonGenerator.CELL_SIZE; i++) {
            level.setBlock(landA.offset(DungeonGenerator.CELL_SIZE - 1, 0, i),
                    Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
            level.setBlock(landB.offset(0, 0, i), Blocks.DIRT.defaultBlockState(), 3);
        }
        DungeonGenerator.blendLandBoundaryForGameTest(level, 0, 0, 1, 0, "deepslate", "dirt");
        int transitionBlocks = 0;
        for (int i = 0; i < DungeonGenerator.CELL_SIZE; i++) {
            if (level.getBlockState(landA.offset(DungeonGenerator.CELL_SIZE - 1, 0, i)).is(Blocks.GRAVEL)) transitionBlocks++;
            if (level.getBlockState(landB.offset(0, 0, i)).is(Blocks.GRAVEL)) transitionBlocks++;
        }
        helper.assertTrue(transitionBlocks > 0,
                "Different land materials must receive deterministic gravel transition patches at their shared edge.");
        helper.succeed();
    }

    @GameTest(maxTicks = 1200)
    public void dungeonGeneratorBuildsArrivalRoomAcrossMultipleTicks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        loadGroupChunks(level, 0, 0);
        DungeonSavedData state = DungeonSavedData.get(level);
        DungeonGenerator.GroupBuilder builder =
                DungeonGenerator.createGroupBuilder(level, 0, 0, state.sessionId());
        builder.step();
        runBuilder(helper, builder, () -> {
            helper.assertTrue(state.isSpawnRoomInitialized(),
                    "The first arrival-group build must initialize the permanent 3x3 spawn core.");
            helper.assertTrue(DungeonGenerator.isStaticSpawnRoomPosition(DungeonGenerator.GRID_ORIGIN),
                    "The 27x9x27 owner-authored spawn footprint must cover the Dungeon origin.");
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                helper.assertTrue(state.cellStamp(dx, dz) == state.sessionId(),
                        "All nine permanent spawn-core cells must be current for every session.");
            helper.succeed();
        });
    }


    @GameTest
    public void dungeonPermanentSpawnCoreUsesOwnerAuthoredBuildingSpawn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        loadGroupChunks(level, -2, -2);
        loadGroupChunks(level, -2, 0);
        loadGroupChunks(level, 0, -2);
        loadGroupChunks(level, 0, 0);
        DungeonSavedData saved = DungeonSavedData.get(level);
        saved.markSpawnRoomInitialized(); // Simulate an A1 world whose old Spawn was already marked initialized.
        helper.assertTrue(!saved.isSpawnTemplateV2(), "An A1 Spawn must be eligible for one-time template migration.");
        helper.assertTrue(DungeonGenerator.ensureStaticSpawnRoom(level),
                "The 27x9x27 owner-authored building_spawn1 must be placeable and migrate old worlds.");
        helper.assertTrue(saved.isSpawnTemplateV2(), "The upgraded Spawn template version must persist.");
        helper.assertTrue(DungeonGenerator.isStaticSpawnRoomPosition(new BlockPos(-13, 63, -13))
                        && DungeonGenerator.isStaticSpawnRoomPosition(new BlockPos(13, 71, 13)),
                "The permanent spawn protection must cover the full 27x9x27 footprint.");
        helper.assertTrue(!DungeonGenerator.isStaticSpawnRoomPosition(new BlockPos(14, 64, 0)),
                "Blocks immediately outside building_spawn must remain eligible for room generation and reset.");
        helper.succeed();
    }

    @GameTest
    public void dungeonRoomChanceWeightsUseFlexibleCategories(GameTestHelper helper) {
        helper.assertTrue(DungeonGenerator.roomChancePercentForGameTest("land") == 49
                        && DungeonGenerator.roomChancePercentForGameTest("building") == 29
                        && DungeonGenerator.roomChancePercentForGameTest("decoration") == 20,
                "Open small-room generation must increase land/tree while keeping building common.");
        helper.assertTrue(DungeonGenerator.largeRoomChancePercentForGameTest("area") == 1
                        && DungeonGenerator.largeRoomChancePercentForGameTest("building") == 1,
                "Large groups retain a reduced 2% combined chance for a more open Dungeon.");
        helper.assertTrue(DungeonGenerator.roomChancePercentForGameTest("ladder_room1") == -1
                        && DungeonGenerator.roomChancePercentForGameTest("normal_room") == -1,
                "Removed legacy room names must not remain selectable categories.");
        helper.assertTrue(DungeonGenerator.totalRoomChancePercentForGameTest() == 100,
                "Small categories plus the large-group chance must total 100%.");
        helper.succeed();
    }

    @GameTest
    public void dungeonNewRoomVariantsAreSelectableWithinApprovedCategoryWeights(GameTestHelper helper) {
        RandomSource smallRandom = RandomSource.create(0xA84L);
        for (String category : List.of("land", "building", "decoration")) {
            List<String> variants = DungeonGenerator.smallRoomVariantsForGameTest(category);
            Set<String> selected = new java.util.HashSet<>();
            for (int i = 0; i < 2048; i++) {
                selected.add(DungeonGenerator.chooseSmallRoomVariantForGameTest(category, smallRandom));
            }
            double chanceTotal = variants.stream()
                    .mapToDouble(DungeonGenerator::smallRoomVariantChancePercentForGameTest).sum();
            helper.assertTrue(selected.containsAll(variants),
                    "Every authored small-room variant must be reachable from category " + category
                            + "; selected=" + selected + ", variants=" + variants);
            helper.assertTrue(Math.abs(chanceTotal - DungeonGenerator.roomChancePercentForGameTest(category)) < 0.000001D,
                    "Small-room variants must preserve the approved category chance for " + category);
        }

        RandomSource largeRandom = RandomSource.create(0xA84BEEFL);
        for (String category : List.of("area", "building")) {
            List<String> variants = DungeonGenerator.largeRoomVariantsForGameTest(category);
            Set<String> selected = new java.util.HashSet<>();
            for (int i = 0; i < 2048; i++) {
                selected.add(DungeonGenerator.chooseLargeRoomVariantForGameTest(category, largeRandom));
            }
            double chanceTotal = variants.stream()
                    .mapToDouble(DungeonGenerator::largeRoomVariantChancePercentForGameTest).sum();
            helper.assertTrue(selected.containsAll(variants),
                    "Every authored Large Room variant must be reachable from category " + category
                            + "; selected=" + selected + ", variants=" + variants);
            helper.assertTrue(Math.abs(chanceTotal - DungeonGenerator.largeRoomChancePercentForGameTest(category)) < 0.000001D,
                    "Large-room variants must preserve the category chance for " + category);
        }
        helper.assertTrue(DungeonGenerator.largeRoomVariantsForGameTest("building").contains("18x9x18_building_market1"),
                "Market must remain available as a building-category variant.");
        helper.succeed();
    }

    @GameTest
    public void generatedDungeonRoomsSpawnOnlyTheApprovedVanillaMobRoster(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonMobService.clearDungeonMobsForGameTest(level);
        BlockPos raw = helper.absolutePos(new BlockPos(0, 1, 0));
        int roomCellX = Math.floorDiv(raw.getX() - DungeonGenerator.GRID_ORIGIN.getX()
                + DungeonGenerator.CELL_SIZE / 2, DungeonGenerator.CELL_SIZE);
        int roomCellZ = Math.floorDiv(raw.getZ() - DungeonGenerator.GRID_ORIGIN.getZ()
                + DungeonGenerator.CELL_SIZE / 2, DungeonGenerator.CELL_SIZE);
        BlockPos origin = DungeonGenerator.cellOrigin(DungeonGenerator.GRID_ORIGIN, roomCellX, roomCellZ);
        ServerPlayer testPlayer = helper.makeMockServerPlayerInLevel();
        testPlayer.setPos(origin.getX() + 4.5D, origin.getY() + 1.0D, origin.getZ() + 4.5D);
        for (int x = 0; x < DungeonGenerator.CELL_SIZE; x++) {
            for (int z = 0; z < DungeonGenerator.CELL_SIZE; z++) {
                level.setBlock(origin.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
                for (int y = 1; y < DungeonGenerator.ROOM_HEIGHT; y++) {
                    level.setBlock(origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        BlockPos outerEast = origin.offset(4 * DungeonGenerator.CELL_SIZE, 0, 0);
        level.getChunk(Math.floorDiv(outerEast.getX(), 16), Math.floorDiv(outerEast.getZ(), 16));
        for (int x = 0; x < DungeonGenerator.CELL_SIZE; x++) {
            for (int z = 0; z < DungeonGenerator.CELL_SIZE; z++) {
                level.setBlock(outerEast.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
                for (int y = 1; y < DungeonGenerator.ROOM_HEIGHT; y++) {
                    level.setBlock(outerEast.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        DungeonSavedData.get(level).stampCell(roomCellX + 4, roomCellZ);
        helper.assertTrue(DungeonMobService.safeFootingForGameTest(level, outerEast.offset(4, 1, 4)),
                "The outer-ring test room must have a valid floor and two clear blocks at production dungeon height.");
        int spawned = DungeonMobService.spawnRoomMobsForGameTest(
                level, origin, DungeonGenerator.CELL_SIZE, RandomSource.create(12345L), testPlayer);
        AABB roomBounds = new AABB(outerEast.getX(), outerEast.getY(), outerEast.getZ(),
                outerEast.getX() + DungeonGenerator.CELL_SIZE, outerEast.getY() + DungeonGenerator.ROOM_HEIGHT,
                outerEast.getZ() + DungeonGenerator.CELL_SIZE);
        var roomMobs = level.getEntities((Entity) null, roomBounds,
                entity -> entity instanceof Mob mob && mob.getCustomName() != null);
        helper.assertTrue(spawned == 1 && roomMobs.size() == 1,
                "A mob group must spawn in the radius-four outer ring; spawned=" + spawned + ", found=" + roomMobs.size()
                        + ", player=" + testPlayer.position() + ", outer=" + outerEast);
        for (Entity entity : roomMobs) {
            helper.assertTrue(DungeonMobService.isSupportedMobTypeForGameTest(entity.getType()),
                    "Only the eight owner-approved Dungeon mob types may spawn.");
            helper.assertTrue(entity.getCustomName().getString().contains(" | "),
                    "Every spawned mob must immediately receive its dungeon nameplate.");
            helper.assertTrue(entity.distanceToSqr(testPlayer) >= (double) DungeonMobService.SAFE_PLAYER_DISTANCE
                            * DungeonMobService.SAFE_PLAYER_DISTANCE,
                    "Every newly spawned mob must remain at least 24 blocks from the player.");
        }
        helper.assertTrue(DungeonMobService.roomMobTypeCountForGameTest() == 8
                        && DungeonMobService.availableRoomMobTypeCountForGameTest() == 8
                        && DungeonMobService.isSupportedMobTypeForGameTest(EntityTypes.ZOMBIE)
                        && DungeonMobService.isSupportedMobTypeForGameTest(EntityTypes.HUSK)
                        && DungeonMobService.isSupportedMobTypeForGameTest(EntityTypes.SKELETON)
                        && DungeonMobService.isSupportedMobTypeForGameTest(EntityTypes.STRAY)
                        && DungeonMobService.isSupportedMobTypeForGameTest(EntityTypes.BOGGED)
                        && DungeonMobService.isSupportedMobTypeForGameTest(EntityTypes.SPIDER)
                        && DungeonMobService.isSupportedMobTypeForGameTest(EntityTypes.CAVE_SPIDER)
                        && DungeonMobService.isSupportedMobTypeForGameTest(EntityTypes.WITHER_SKELETON)
                        && !DungeonMobService.isSupportedMobTypeForGameTest(EntityTypes.DROWNED)
                        && !DungeonMobService.isSupportedMobTypeForGameTest(EntityTypes.CREEPER)
                        && DungeonMobService.SAFE_PLAYER_DISTANCE == 24,
                "The exact 26.3 Dungeon roster contains Zombie, Husk, Skeleton, Stray, Bogged, Spider, Cave Spider, and Wither Skeleton.");
        helper.succeed();
    }

    @GameTest(maxTicks = 1200)
    public void dungeonGroupBuilderRemovesItemDropsCreatedAfterInitialEntitySweep(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int groupX = 20, groupZ = 20;
        loadGroupChunks(level, groupX, groupZ);
        DungeonSavedData state = DungeonSavedData.get(level);
        BlockPos origin = DungeonGenerator.cellOrigin(DungeonGenerator.GRID_ORIGIN, groupX, groupZ);
        DungeonGenerator.GroupBuilder builder =
                DungeonGenerator.createGroupBuilder(level, groupX, groupZ, state.sessionId());
        helper.assertTrue(!builder.step() && builder.phaseName().equals("CLEAR_BLOCKS"),
                "The first builder step must finish the initial entity sweep.");
        ItemEntity lateDrop = new ItemEntity(level, origin.getX() + 4.5D, 64.0D,
                origin.getZ() + 4.5D, new ItemStack(Items.COBBLESTONE));
        level.addFreshEntity(lateDrop);
        helper.assertTrue(!builder.step() && builder.phaseName().equals("CLEAR_DROPPED_ENTITIES"),
                "The old block volume must be cleared before the late-drop sweep.");
        helper.assertTrue(!builder.step() && builder.phaseName().equals("SELECT") && !lateDrop.isAlive(),
                "ItemEntity objects created after the initial sweep must be removed before template selection.");
        helper.succeed();
    }

    @GameTest
    public void dungeonContainersReceiveWeightedBooksAndIndependentKarsha(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos chestPos = helper.absolutePos(new BlockPos(5, 1, 5));
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
        helper.assertTrue(level.getBlockEntity(chestPos) instanceof Container,
                "A placed chest must expose a Container block entity.");
        Container container = (Container) level.getBlockEntity(chestPos);
        int placed = DungeonGenerator.fillContainerForGameTest(level, container, chestPos,
                RandomSource.create(12345L), 50, "MYTHIC", 0.0D, 0.0D);
        helper.assertTrue(placed >= 2, "A successful independent book and Karsha roll must fill both entries.");

        ItemStack generatedBook = ItemStack.EMPTY;
        int karshaCount = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.is(Items.ENCHANTED_BOOK)) generatedBook = stack;
            if (stack.is(KarshaItem.INSTANCE)) karshaCount += stack.getCount();
        }
        helper.assertTrue(!generatedBook.isEmpty()
                        && !generatedBook.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).isEmpty()
                        && !DungeonGenerator.containsQuestGatedBookEnchantmentsForGameTest(generatedBook)
                        && DungeonGenerator.bookEnchantmentsAreTargetCompatibleForGameTest(generatedBook),
                "Generated books must contain distinct target-compatible enchantments and exclude quest-gated enchants.");
        int enchantmentCount = generatedBook.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY)
                .keySet().size();
        helper.assertTrue(enchantmentCount >= 1 && enchantmentCount <= 4,
                "One generated book must contain one to four distinct enchantments.");
        helper.assertTrue(karshaCount == DungeonMobService.karshaQuantityForGameTest(50, "MYTHIC"),
                "Container Karsha quantity must use the same Level/Rarity formula as mob drops.");

        net.minecraft.world.SimpleContainer bookOnly = new net.minecraft.world.SimpleContainer(27);
        net.minecraft.world.SimpleContainer karshaOnly = new net.minecraft.world.SimpleContainer(27);
        DungeonGenerator.fillContainerForGameTest(level, bookOnly, BlockPos.ZERO, RandomSource.create(5L),
                50, "MYTHIC", 0.0D, 1.0D);
        DungeonGenerator.fillContainerForGameTest(level, karshaOnly, BlockPos.ZERO, RandomSource.create(7L),
                50, "MYTHIC", 1.0D, 0.0D);
        helper.assertTrue(bookOnly.getItems().stream().anyMatch(stack -> stack.is(Items.ENCHANTED_BOOK))
                        && bookOnly.getItems().stream().noneMatch(stack -> stack.is(KarshaItem.INSTANCE))
                        && karshaOnly.getItems().stream().noneMatch(stack -> stack.is(Items.ENCHANTED_BOOK))
                        && karshaOnly.getItems().stream().anyMatch(stack -> stack.is(KarshaItem.INSTANCE)),
                "Book and Karsha rolls must succeed or fail independently.");

        helper.assertTrue(DungeonGenerator.bookAppearanceChanceForGameTest(1, "COMMON") == 0.05D
                        && DungeonGenerator.bookAppearanceChanceForGameTest(100_000, "MYTHIC") == 0.05D
                        && DungeonGenerator.bookEnchantmentCountForGameTest(1, "COMMON", 0.0D) == 1
                        && DungeonGenerator.bookEnchantmentCountForGameTest(1, "MYTHIC", 0.999D) == 4,
                "Enchanted Books use one fixed 5% category roll; multi-enchantment quality still follows Loot Score.");
        helper.succeed();
    }

    @GameTest(maxTicks = 1200)
    public void unboundedDungeonGridSupportsNegativeAndFarCoordinates(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int cellX = 7, cellZ = -9;
        int anchorX = Math.floorDiv(cellX, 2) * 2;
        int anchorZ = Math.floorDiv(cellZ, 2) * 2;
        loadGroupChunks(level, anchorX, anchorZ);
        DungeonSavedData state = DungeonSavedData.get(level);
        DungeonGenerator.GroupBuilder builder =
                DungeonGenerator.createGroupBuilder(level, anchorX, anchorZ, state.sessionId());
        runBuilder(helper, builder, () -> {
            helper.assertTrue(state.cellStamp(anchorX, anchorZ) == state.sessionId()
                            && state.cellStamp(anchorX + 1, anchorZ + 1) == state.sessionId(),
                    "Far negative-coordinate groups must stamp all four cells.");
            helper.succeed();
        });
    }

    @GameTest(maxTicks = 1200)
    public void dungeonGroupBuilderClearsOldBlocksAtRuntimeGridOrigin(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int groupX = 20, groupZ = 20;
        loadGroupChunks(level, groupX, groupZ);
        DungeonSavedData state = DungeonSavedData.get(level);
        BlockPos origin = DungeonGenerator.GRID_ORIGIN.offset(groupX * 9 - 4, 0, groupZ * 9 - 4);
        BlockPos oldChest = origin.offset(17, 8, 17);
        level.setBlock(oldChest, Blocks.CHEST.defaultBlockState(), 3);
        Container oldContainer = (Container) level.getBlockEntity(oldChest);
        oldContainer.setItem(0, new ItemStack(Items.DIAMOND, 3));
        oldContainer.setChanged();
        level.setBlock(oldChest.offset(0, 0, -1), Blocks.BEDROCK.defaultBlockState(), 3);
        DungeonGenerator.GroupBuilder builder =
                DungeonGenerator.createGroupBuilder(level, groupX, groupZ, state.sessionId());
        helper.assertTrue(!builder.step() && builder.phaseName().equals("CLEAR_BLOCKS"),
                "The initial entity-clear phase must complete first.");
        helper.assertTrue(!builder.step() && builder.phaseName().equals("CLEAR_DROPPED_ENTITIES"),
                "The old room blocks must be removed before the drop-cleanup phase.");
        helper.assertTrue(!builder.step() && builder.phaseName().equals("SELECT"),
                "The late-drop cleanup phase must finish before room selection.");
        helper.assertTrue(!level.getBlockState(oldChest).is(Blocks.CHEST)
                        && !level.getBlockState(oldChest.offset(0, 0, -1)).is(Blocks.BEDROCK),
                "Old container blocks and player-placed blocks must be cleared at the runtime GRID_ORIGIN offset.");
        helper.succeed();
    }

    @GameTest
    public void dungeonQueueEnqueueDedupRadiusAndSessionReset(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        loadGroupChunks(level, -2, -2);
        loadGroupChunks(level, -2, 0);
        loadGroupChunks(level, 0, -2);
        loadGroupChunks(level, 0, 0);
        helper.assertTrue(DungeonGenerator.ensureStaticSpawnRoom(level),
                "Initialize the permanent 3x3 spawn core before testing session queue retirement.");
        DungeonGenerationQueue.clearForGameTest(level);
        DungeonSavedData state = DungeonSavedData.get(level);

        // CHUNK_LOAD's handler only discovers candidate group keys; it must not mutate world blocks.
        BlockPos marker = DungeonGenerator.GRID_ORIGIN.offset(100 * 9 - 4, 0, 100 * 9 - 4);
        level.setBlock(marker, Blocks.DIAMOND_BLOCK.defaultBlockState(), 3);
        LevelChunk loaded = level.getChunk(56, 56);
        DungeonGenerationQueue.enqueueCandidatesForChunk(level, loaded);
        helper.assertTrue(DungeonGenerationQueue.hasPendingForGameTest(level, 100, 100),
                "Chunk-load discovery must enqueue the nearby group.");
        helper.assertTrue(level.getBlockState(marker).is(Blocks.DIAMOND_BLOCK),
                "Chunk-load discovery must not synchronously place or clear blocks.");

        boolean first = DungeonGenerationQueue.enqueueForGameTest(level, 200, -400, false);
        boolean duplicate = DungeonGenerationQueue.enqueueForGameTest(level, 200, -400, false);
        boolean priorityUpgrade = DungeonGenerationQueue.enqueueForGameTest(level, 200, -400, true);
        helper.assertTrue(first && !duplicate && !priorityUpgrade
                        && DungeonGenerationQueue.hasPendingForGameTest(level, 200, -400),
                "Packed group keys must deduplicate repeated discoveries while allowing priority promotion.");

        helper.assertTrue(DungeonGenerationQueue.PLAYER_RADIUS_CHUNKS == 6
                        && DungeonGenerationQueue.builderStepsPerTickForGameTest() == 2
                        && DungeonGenerationQueue.groupWithinPlayerRadiusForGameTest(10, 0, 0, 0),
                "Pre-generation must remain bounded to the configured six-chunk radius.");
        helper.assertTrue(!DungeonGenerationQueue.groupWithinPlayerRadiusForGameTest(12, 0, 0, 0),
                "A group extending beyond the six-chunk radius must be rejected.");

        state.stampCell(4, 6);
        state.stampCell(5, 6);
        state.stampCell(4, 7);
        state.stampCell(5, 7);
        boolean currentGroupEnqueued = DungeonGenerationQueue.enqueueForGameTest(level, 4, 6, false);
        helper.assertTrue(!currentGroupEnqueued && !DungeonGenerationQueue.hasPendingForGameTest(level, 4, 6),
                "A group already stamped for this session must not be regenerated or refill its loot.");

        state.stampCell(0, 0);
        state.stampCell(1, 0);
        state.stampCell(0, 1);
        state.stampCell(1, 1);
        DungeonGenerationQueue.enqueueForGameTest(level, 8, 8, false);
        DungeonGenerationQueue.startForGameTest(level, 8, 8);
        long now = level.getGameTime();
        DungeonSessionService.reconcileOccupancyForGameTest(level, 2, now);
        long previous = state.sessionId();
        helper.assertTrue(state.isSessionOccupied(), "A non-empty Dungeon player count must mark occupancy.");
        DungeonSessionService.reconcileOccupancyForGameTest(level, 0, now + 1);
        helper.assertTrue(state.sessionId() == previous && state.isSessionOccupied(),
                "A transient empty player count must wait for the death/respawn grace period.");
        DungeonSessionService.reconcileOccupancyForGameTest(level, 0, now + 1 + DungeonSessionService.emptySessionGraceTicksForGameTest());
        for (int tick = 0; tick < 20 && DungeonResetService.isResettingForGameTest(level); tick++)
            DungeonResetService.tickForGameTest(level.getServer());
        helper.assertTrue(!DungeonResetService.isResettingForGameTest(level),
                "The asynchronous cleanup must finish before stale groups are requeued.");
        long resetSession = state.sessionId();
        helper.assertTrue(resetSession == previous + 1 && !state.isSessionOccupied(),
                "Occupied -> empty must advance the session exactly once and clear occupancy.");
        helper.assertTrue(!DungeonGenerationQueue.isActiveForGameTest(level),
                "The active builder from the previous session must be cancelled.");
        helper.assertTrue(DungeonGenerationQueue.pendingCountForGameTest(level) >= 2
                        && !DungeonGenerationQueue.hasPendingForGameTest(level, 0, 0)
                        && DungeonGenerationQueue.hasPendingForGameTest(level, 4, 6)
                        && DungeonGenerationQueue.hasPendingForGameTest(level, 8, 8)
                        && state.cellStamp(8, 8) != resetSession,
                "Reset must requeue completed stale groups and any partially generated active group.");
        DungeonSessionService.reconcileOccupancyForGameTest(level, 0, now + 2 + DungeonSessionService.emptySessionGraceTicksForGameTest());
        helper.assertTrue(state.sessionId() == resetSession,
                "Repeated empty ticks must not increment sessionId more than once.");
        DungeonGenerationQueue.clearForGameTest(level);
        helper.succeed();
    }

    @GameTest
    public void dungeonSpawnRoomReservationIsPermanent(GameTestHelper helper) {
        helper.assertTrue(DungeonGenerator.isStaticSpawnRoomPosition(new BlockPos(0, 64, 0)),
                "The full 27x9x27 building_spawn must remain reserved as the permanent UnboundDungeon spawn area.");
        helper.assertTrue(!DungeonGenerator.isStaticSpawnRoomPosition(new BlockPos(14, 64, 0)),
                "The first room immediately outside the 27x27 spawn footprint must remain outside the static footprint.");
        helper.succeed();
    }

    @GameTest
    public void unboundDungeonSpawnPlacementPreservesAuthoredNbt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos actualOrigin = helper.absolutePos(new BlockPos(300, 64, 300));
        BlockPos referenceOrigin = actualOrigin.offset(32, 0, 0);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            level.getChunk(Math.floorDiv(actualOrigin.getX() + x * 9, 16), Math.floorDiv(actualOrigin.getZ() + z * 9, 16));
            level.getChunk(Math.floorDiv(referenceOrigin.getX() + x * 9, 16), Math.floorDiv(referenceOrigin.getZ() + z * 9, 16));
        }
        StructureTemplate template = level.getServer().getStructureTemplateManager().get(
                Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon/27x9x27/27x9x27_building_spawn1")).orElse(null);
        helper.assertTrue(template != null && template.getSize().equals(new Vec3i(27, 9, 27)),
                "The authored building_spawn NBT must be present at 27x9x27.");
        helper.assertTrue(DungeonGenerator.placeStaticSpawnRoomAtForGameTest(level, actualOrigin),
                "The authored spawn template must be placeable without palette rewriting.");
        template.placeInWorld(level, referenceOrigin, referenceOrigin,
                new StructurePlaceSettings().setIgnoreEntities(true), level.getRandom(), 2);
        for (int x = 0; x < 27; x++) for (int y = 0; y < 9; y++) for (int z = 0; z < 27; z++) {
            BlockPos offset = new BlockPos(x, y, z);
            helper.assertTrue(level.getBlockState(actualOrigin.offset(offset)).equals(
                            level.getBlockState(referenceOrigin.offset(offset))),
                    "Spawn placement must preserve the authored NBT palette at " + offset + ".");
        }
        helper.succeed();
    }

    @GameTest(maxTicks = 1200)
    public void dungeonGroupBuilderNeverRunsAutomaticDoorCarving(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int anchorX = 44, anchorZ = -44;
        loadGroupChunks(level, anchorX, anchorZ);
        DungeonGenerator.GroupBuilder builder = DungeonGenerator.createGroupBuilder(
                level, anchorX, anchorZ, DungeonSavedData.get(level).sessionId());
        runBuilderWithoutDoorPhase(helper, builder, helper::succeed);
    }

    @GameTest
    public void unboundDungeonPlayerBlockProtectionIsDimensionScoped(GameTestHelper helper) {
        helper.assertTrue(DungeonBlockProtectionService.shouldBlockPlayerMutation(DungeonDimensions.DUNGEON),
                "Players must not break or place blocks inside the UnboundDungeon.");
        helper.assertTrue(!DungeonBlockProtectionService.shouldBlockPlayerMutation(Level.OVERWORLD),
                "Player block interaction must remain unchanged outside the UnboundDungeon.");
        helper.succeed();
    }

    @GameTest
    public void unboundDungeonMobGriefingIsDimensionScoped(GameTestHelper helper) {
        helper.assertTrue(DungeonMobGriefingService.shouldSuppressRuleForGameTest(
                        DungeonDimensions.DUNGEON, GameRules.MOB_GRIEFING, true, false),
                "Mob block griefing must be disabled inside the UnboundDungeon.");
        helper.assertTrue(DungeonMobGriefingService.shouldSuppressRuleForGameTest(
                        DungeonDimensions.DUNGEON, GameRules.PROJECTILES_CAN_BREAK_BLOCKS, false, true),
                "Mob-owned projectiles must not break UnboundDungeon blocks.");
        helper.assertTrue(!DungeonMobGriefingService.shouldSuppressRuleForGameTest(
                        Level.OVERWORLD, GameRules.MOB_GRIEFING, true, false),
                "The global mobGriefing rule must remain unchanged outside the UnboundDungeon.");
        helper.assertTrue(!DungeonMobGriefingService.shouldSuppressRuleForGameTest(
                        DungeonDimensions.DUNGEON, GameRules.MOB_GRIEFING, false, false),
                "Non-mob entity ticks must not be treated as mob griefing.");
        helper.succeed();
    }

    @GameTest
    public void unboundDungeonDarknessRefreshesEveryFiveSeconds(GameTestHelper helper) {
        helper.assertTrue(DungeonAtmosphereService.darknessDurationForGameTest() == 200,
                "Dungeon Darkness must last ten seconds per application.");
        helper.assertTrue(DungeonAtmosphereService.darknessRefreshIntervalForGameTest() == 100
                        && DungeonAtmosphereService.usesPeriodicPulseForGameTest(),
                "Dungeon Darkness must refresh every five seconds while the player remains inside.");
        helper.assertTrue(!DungeonAtmosphereService.shouldRefreshDarknessForGameTest(99, 100)
                        && DungeonAtmosphereService.shouldRefreshDarknessForGameTest(100, 100),
                "The refresh boundary must occur exactly at five seconds.");
        helper.succeed();
    }

    @GameTest
    public void unboundDungeonMobNameplateShowsRarityTierAndLevel(GameTestHelper helper) {
        var nameplate = DungeonMobService.formatNameplateForGameTest("Zombie", "Elite", 12, "MYTHIC");
        helper.assertTrue(nameplate.getString().equals("Zombie | Mythic | Level 12"),
                "Mob nameplates must show variant name, color-coded rarity tier, and the literal Level label.");
        helper.assertTrue(DungeonMobService.colorForRarityForGameTest("MYTHIC") == ChatFormatting.RED,
                "Mythic rarity must use the approved red name color.");
        helper.assertTrue(DungeonMobService.levelForDepthForGameTest(1) == 1
                        && DungeonMobService.levelForDepthForGameTest(11) == 11
                        && DungeonMobService.levelForDepthForGameTest(50) == 50
                        && DungeonMobService.levelForDepthForGameTest(100) == 100,
                "Mob Level must follow the player's session Depth, not distance from the Dungeon origin.");
        helper.succeed();
    }

    @GameTest
    public void dungeonResetClearsTheFullTwentySevenBlockVerticalRoomHeight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        loadGroupChunks(level, 4, 4);
        DungeonSavedData saved = DungeonSavedData.get(level);
        BlockPos origin = DungeonGenerator.cellOrigin(DungeonGenerator.GRID_ORIGIN, 4, 4);
        BlockPos upperBlock = origin.offset(4, 20, 4);
        BlockPos lootPos = origin.offset(5, 1, 5);
        BlockPos highMobPos = origin.offset(4, 200, 4);
        level.setBlock(upperBlock, Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
        level.setBlock(lootPos, Blocks.CHEST.defaultBlockState(), 3);
        Container lootChest = level.getBlockEntity(lootPos) instanceof Container container ? container : null;
        Mob highMob = EntityTypes.ZOMBIE.spawn(level, highMobPos, EntitySpawnReason.EVENT);
        helper.assertTrue(lootChest != null && highMob != null,
                "The reset fixture must include a loot container and a mob above the authored room height.");
        lootChest.setItem(0, new ItemStack(Items.DIAMOND));
        saved.setCellHeight(4, 4, 27);
        saved.stampCell(4, 4, 27);
        helper.assertTrue(DungeonResetService.clearCellForGameTest(level, 4, 4)
                        && level.getBlockState(upperBlock).isAir()
                        && level.getBlockState(lootPos).isAir() && lootChest.isEmpty()
                        && !highMob.isAlive()
                        && saved.cellHeight(4, 4) == DungeonGenerator.ROOM_HEIGHT,
                "Reset must clear vertical structure, container loot, and every non-player entity in the target chunk column before retiring the cell.");
        helper.succeed();
    }

    @GameTest
    public void dungeonResetDeletesDroppedItemsFromClearedChunks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos dropPos = helper.absolutePos(new BlockPos(4, 64, 4));
        ItemEntity drop = new ItemEntity(level, dropPos.getX() + 0.5D, dropPos.getY(),
                dropPos.getZ() + 0.5D, new ItemStack(Items.DIAMOND));
        ItemEntity fallenDrop = new ItemEntity(level, dropPos.getX() + 0.5D, 0.0D,
                dropPos.getZ() + 0.5D, new ItemStack(Items.SOUL_LANTERN));
        level.addFreshEntity(drop);
        level.addFreshEntity(fallenDrop);
        int chunkX = Math.floorDiv(dropPos.getX(), 16);
        int chunkZ = Math.floorDiv(dropPos.getZ(), 16);
        DungeonResetService.discardChunkEntitiesForGameTest(level, chunkX, chunkZ);
        helper.assertTrue(!drop.isAlive() && !fallenDrop.isAlive(),
                "Loose drops, including Soul Lanterns that fell below the room, must be discarded throughout the chunk column.");
        helper.succeed();
    }

    @GameTest
    public void dungeonResetRemovesNewDropsThatMoveIntoSafeAreaButPreservesExistingItems(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        loadGroupChunks(level, 2, 0);
        BlockPos safeOrigin = DungeonSafeAreaService.gridOriginForGameTest(0, 0);
        DungeonSafeAreaService.recordAreaForGameTest(level, 0, 0, safeOrigin, new Vec3i(27, 9, 27),
                List.of(), List.of(), List.of());

        BlockPos existingPos = safeOrigin.offset(13, 1, 13);
        BlockPos outsidePos = safeOrigin.offset(27, 1, 13);
        ItemEntity existingSafeAreaItem = new ItemEntity(level, existingPos.getX() + 0.5D,
                existingPos.getY(), existingPos.getZ() + 0.5D, new ItemStack(Items.DIAMOND));
        ItemEntity lateDrop = new ItemEntity(level, outsidePos.getX() + 0.5D,
                outsidePos.getY(), outsidePos.getZ() + 0.5D, new ItemStack(Items.EMERALD));
        level.addFreshEntity(existingSafeAreaItem);
        level.addFreshEntity(lateDrop);

        BlockPos movedIntoSafeArea = safeOrigin.offset(26, 1, 13);
        boolean cleared = DungeonResetService.clearCellForGameTest(level, 2, 0,
                () -> lateDrop.setPos(movedIntoSafeArea.getX() + 0.5D,
                        movedIntoSafeArea.getY(), movedIntoSafeArea.getZ() + 0.5D));
        helper.assertTrue(cleared && existingSafeAreaItem.isAlive() && !lateDrop.isAlive(),
                "Reset must preserve entities present in Safe Area before clearing, but remove new drops that enter it afterward.");
        helper.succeed();
    }

    @GameTest
    public void dungeonResetQueueLockCancelsPartialGeneration(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonGenerationQueue.clearForGameTest(level);
        DungeonSavedData state = DungeonSavedData.get(level);
        DungeonGenerationQueue.startForGameTest(level, 12, -8);
        Set<Long> cells = DungeonGenerationQueue.cancelForResetAndGetCells(level);
        helper.assertTrue(DungeonGenerationQueue.isResetLockedForGameTest(level),
                "Reset must pause further generation while rooms are being cleared.");
        helper.assertTrue(!DungeonGenerationQueue.isActiveForGameTest(level)
                        && cells.contains(DungeonSavedData.packCell(12, -8))
                        && cells.contains(DungeonSavedData.packCell(13, -7)),
                "A partially generated group must contribute all four cells to the reset target.");
        DungeonGenerationQueue.finishReset(level);
        helper.assertTrue(!DungeonGenerationQueue.isResetLockedForGameTest(level),
                "Generation must resume only after reset completion.");
        DungeonGenerationQueue.clearForGameTest(level);
        helper.succeed();
    }

    @GameTest
    public void dungeonResetDoesNotCountAnUnloadedChunkAsCleared(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int cellX = 1000, cellZ = 1000;
        int minX = DungeonGenerator.GRID_ORIGIN.getX() + cellX * DungeonGenerator.CELL_SIZE - 4;
        int minZ = DungeonGenerator.GRID_ORIGIN.getZ() + cellZ * DungeonGenerator.CELL_SIZE - 4;
        int chunkX = Math.floorDiv(minX, 16), chunkZ = Math.floorDiv(minZ, 16);
        DungeonSavedData saved = DungeonSavedData.get(level);
        saved.stampCell(cellX, cellZ, DungeonGenerator.ROOM_HEIGHT);
        long previousSession = saved.sessionId();
        saved.advanceSession();
        long currentSession = saved.sessionId();
        helper.assertTrue(!level.getChunkSource().hasChunk(chunkX, chunkZ),
                "The counter fixture must begin with an actually unloaded target chunk.");
        int processedChunks = DungeonResetService.processCellClearForGameTest(level, cellX, cellZ);
        helper.assertTrue(processedChunks == 0 && saved.cellStamp(cellX, cellZ) == previousSession
                        && saved.cellStamp(cellX, cellZ) != currentSession
                        && !level.getChunkSource().hasChunk(chunkX, chunkZ),
                "An unloaded target must remain stale and unforced; it is rebuilt lazily when naturally loaded.");
        helper.assertTrue(!DungeonResetService.chunkReadyForResetForGameTest(false)
                        && DungeonResetService.chunkReadyForResetForGameTest(true),
                "Only a loaded target chunk may enter the clearing and verification pass.");
        helper.assertTrue(DungeonResetService.clearBudgetForGameTest() == 8192
                        && DungeonResetService.entityDiscardBudgetForGameTest() == 128,
                "Block and entity cleanup budgets must remain bounded per tick.");
        helper.succeed();
    }



    @GameTest
    public void dungeonOverflowSpillsIntoLoadedNeighborRoomsWhenCenterRoomIsFull(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos raw = helper.absolutePos(new BlockPos(0, 0, 0));
        int cellX = Math.floorDiv(raw.getX() - DungeonGenerator.GRID_ORIGIN.getX()
                + DungeonGenerator.CELL_SIZE / 2, DungeonGenerator.CELL_SIZE);
        int cellZ = Math.floorDiv(raw.getZ() - DungeonGenerator.GRID_ORIGIN.getZ()
                + DungeonGenerator.CELL_SIZE / 2, DungeonGenerator.CELL_SIZE);
        BlockPos center = DungeonGenerator.cellOrigin(DungeonGenerator.GRID_ORIGIN, cellX, cellZ);
        BlockPos east = DungeonGenerator.GRID_ORIGIN.offset((cellX + 4) * DungeonGenerator.CELL_SIZE, 0,
                cellZ * DungeonGenerator.CELL_SIZE);
        BlockPos south = DungeonGenerator.GRID_ORIGIN.offset(cellX * DungeonGenerator.CELL_SIZE, 0,
                (cellZ + 4) * DungeonGenerator.CELL_SIZE);
        level.getChunk(Math.floorDiv(center.getX(), 16), Math.floorDiv(center.getZ(), 16));
        level.getChunk(Math.floorDiv(east.getX(), 16), Math.floorDiv(east.getZ(), 16));
        level.getChunk(Math.floorDiv(south.getX(), 16), Math.floorDiv(south.getZ(), 16));
        for (BlockPos room : List.of(center, east, south)) {
            for (int x = 0; x < DungeonGenerator.CELL_SIZE; x++) for (int z = 0; z < DungeonGenerator.CELL_SIZE; z++) {
                level.setBlock(room.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
                for (int y = 1; y < DungeonGenerator.ROOM_HEIGHT; y++) {
                    level.setBlock(room.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(center.getX() + 0.5D, center.getY() + 1.0D, center.getZ() + 0.5D);
        for (BlockPos pos : List.of(center.offset(1, 1, 1), center.offset(2, 1, 2), center.offset(3, 1, 3))) {
            Mob existing = EntityTypes.ZOMBIE.spawn(level, pos, net.minecraft.world.entity.EntitySpawnReason.EVENT);
            helper.assertTrue(existing != null, "The three center-room cap mobs must spawn for the fixture.");
            DungeonMobService.markDungeonMobForGameTest(existing);
        }
        DungeonSavedData state = DungeonSavedData.get(level);
        state.stampCell(cellX + 4, cellZ);
        state.stampCell(cellX, cellZ + 4);
        int spawned = DungeonMobService.spawnRoomMobsForGameTest(
                level, center, DungeonGenerator.CELL_SIZE, RandomSource.create(99221L), player);
        int centerCount = DungeonMobService.countMobsInRoomForGameTest(level, center, DungeonGenerator.CELL_SIZE);
        int eastCount = DungeonMobService.countMobsInRoomForGameTest(level, east, DungeonGenerator.CELL_SIZE);
        int southCount = DungeonMobService.countMobsInRoomForGameTest(level, south, DungeonGenerator.CELL_SIZE);
        helper.assertTrue(centerCount == 3 && spawned >= 1 && spawned <= 2,
                "A full center room must spill spawn attempts into the two loaded radius-four safe-ring rooms.");
        helper.assertTrue(eastCount + southCount == spawned && eastCount <= 1 && southCount <= 1,
                "Overflow mobs must respect the one-mob cap in each radius-four outer-ring room.");
        helper.succeed();
    }

    @GameTest
    public void dungeonMobMultiplexingCreatesIndependentCopiesWithinAllCaps(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonMobService.clearDungeonMobsForGameTest(level);
        prepareRelocationRoom(level, -4, 0);
        prepareRelocationRoom(level, 0, 4);
        prepareRelocationRoom(level, 4, 0);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(0.5D, 64.0D, 0.5D);

        int spawned = DungeonMobService.spawnMobWithCopiesForGameTest(
                level, RandomSource.create(77123L), player, EntityTypes.ZOMBIE, 2);
        List<Mob> copies = DungeonMobService.snapshotDungeonMobsForGameTest(level);
        helper.assertTrue(spawned == 2 && copies.size() == 2,
                "The per-tick spawn budget must cap a base Dungeon mob at two copies in this tick. spawned="
                        + spawned + ", tracked=" + copies.size() + ", rooms="
                        + DungeonMobService.relocationDebugForGameTest(level, copies.isEmpty() ? null : copies.get(0), List.of(player)));
        helper.assertTrue(copies.stream().allMatch(mob -> mob.isAlive()
                        && DungeonMobService.isManagedDungeonMob(mob)
                        && DungeonMobService.mobLevelForGameTest(mob) > 0
                        && !DungeonMobService.mobRarityForGameTest(mob).isBlank()),
                "Every copy must be a separately tagged, progressed Dungeon mob with its own Level and Rarity.");
        helper.assertTrue(copies.stream().map(Mob::getUUID).distinct().count() == 2
                        && copies.stream().allMatch(mob -> !DungeonMobService.hasClaimedDepthRewardForGameTest(mob)),
                "Each copy must have a unique entity identity and an independent, initially unclaimed reward.");
        helper.assertTrue(DungeonMobService.countMobsInRoomForGameTest(level,
                        DungeonGenerator.cellOrigin(DungeonGenerator.GRID_ORIGIN, -4, 0), DungeonGenerator.CELL_SIZE) <= 1
                        && DungeonMobService.countMobsInRoomForGameTest(level,
                        DungeonGenerator.cellOrigin(DungeonGenerator.GRID_ORIGIN, 0, 4), DungeonGenerator.CELL_SIZE) <= 1
                        && DungeonMobService.countMobsInRoomForGameTest(level,
                        DungeonGenerator.cellOrigin(DungeonGenerator.GRID_ORIGIN, 4, 0), DungeonGenerator.CELL_SIZE) <= 1
                        && spawned <= DungeonMobService.MAX_SPAWNS_PER_TICK
                        && copies.size() <= DungeonMobService.dynamicMobCapForGameTest(1, 1),
                "Multiplexed mobs must respect per-room, per-tick, and global Dungeon caps.");

        helper.assertTrue(DungeonMobService.claimDepthRewardForGameTest(copies.get(0))
                        && !DungeonMobService.claimDepthRewardForGameTest(copies.get(0))
                        && !DungeonMobService.hasClaimedDepthRewardForGameTest(copies.get(1)),
                "Claiming one mob's kill reward must never claim or duplicate another copy's reward.");
        helper.succeed();
    }

    @GameTest
    public void dungeonMobCapIncreasesWithHighestActiveDepth(GameTestHelper helper) {
        helper.assertTrue(DungeonMobService.dynamicMobCapForGameTest(1, 1) == 30,
                "Depth 1 must retain the base global Dungeon cap of thirty.");
        helper.assertTrue(DungeonMobService.dynamicMobCapForGameTest(1, 5) == 38
                        && DungeonMobService.dynamicMobCapForGameTest(3, 5) == 38,
                "The global cap must rise by two mobs per Depth level, independent of player count.");
        helper.assertTrue(DungeonMobService.dynamicMobCapForGameTest(1, 36) == 100
                        && DungeonMobService.dynamicMobCapForGameTest(2, 100) == 100,
                "The global Dungeon cap must stop increasing at one hundred.");
        helper.assertTrue(DungeonMobService.dynamicMobCapForGameTest(0, 40) == 0,
                "No active Dungeon players must produce a zero spawn cap.");
        helper.succeed();
    }

    @GameTest
    public void dungeonMobDistributionUsesCenterCardinalAndDiagonalCaps(GameTestHelper helper) {
        helper.assertTrue(DungeonMobService.localRoomCapForGameTest(0, 0) == 3,
                "The player-centered room must allow at most three mobs.");
        helper.assertTrue(DungeonMobService.localRoomCapForGameTest(1, 0) == 1
                        && DungeonMobService.localRoomCapForGameTest(-1, 0) == 1
                        && DungeonMobService.localRoomCapForGameTest(0, 1) == 1
                        && DungeonMobService.localRoomCapForGameTest(0, -1) == 1,
                "Each orthogonal neighboring room must allow at most one mob.");
        helper.assertTrue(DungeonMobService.localRoomCapForGameTest(1, 1) == 0
                        && DungeonMobService.localRoomCapForGameTest(-1, -1) == 0
                        && DungeonMobService.localRoomCapForGameTest(2, 0) == 0
                        && DungeonMobService.localRoomCapForGameTest(3, 0) == 0,
                "Diagonal rooms and the intermediate rings must remain empty; the full 3x3 area is capped at seven.");
        helper.assertTrue(DungeonMobService.localRoomCapForGameTest(4, 0) == 1
                        && DungeonMobService.localRoomCapForGameTest(0, -4) == 1
                        && DungeonMobService.localRoomCapForGameTest(4, 4) == 1,
                "The radius-four outer ring may host one mob per room, outside the 24-block player safety radius.");
        helper.succeed();
    }

    @GameTest
    public void dungeonSafeLocationFinderRejectsBlockedLiquidAndHazardSpots(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos feet = helper.absolutePos(new BlockPos(5, 2, 5));
        level.setBlock(feet.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(feet, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(feet.above(), Blocks.AIR.defaultBlockState(), 3);
        helper.assertTrue(DungeonMobService.safeFootingForGameTest(level, feet),
                "A solid, dry floor with two clear blocks must be accepted.");
        level.setBlock(feet.above(), Blocks.STONE.defaultBlockState(), 3);
        helper.assertTrue(!DungeonMobService.safeFootingForGameTest(level, feet),
                "Blocked two-block headroom must be rejected.");
        level.setBlock(feet.above(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(feet, Blocks.WATER.defaultBlockState(), 3);
        helper.assertTrue(!DungeonMobService.safeFootingForGameTest(level, feet),
                "Liquid at the feet must be rejected.");
        level.setBlock(feet, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(feet.below(), Blocks.MAGMA_BLOCK.defaultBlockState(), 3);
        helper.assertTrue(!DungeonMobService.safeFootingForGameTest(level, feet),
                "Hazardous footing must be rejected.");
        helper.succeed();
    }

    @GameTest
    public void dungeonCreepersAreNotInTheSpawnRosterOrCleanupPass(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos creeperPos = helper.absolutePos(new BlockPos(4, 2, 4));
        Mob creeper = EntityTypes.CREEPER.spawn(level, creeperPos, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(creeper != null && creeper.isAlive()
                        && !DungeonMobService.isSupportedMobTypeForGameTest(EntityTypes.CREEPER),
                "Creepers must not be part of the Dungeon custom spawn roster; no per-tick cleanup removes them.");
        helper.assertTrue(DungeonMobService.roomMobTypeCountForGameTest() == 8
                        && !DungeonMobService.isSupportedMobTypeForGameTest(EntityTypes.DROWNED)
                        && DungeonMobService.isSupportedMobTypeForGameTest(EntityTypes.SPIDER)
                        && DungeonMobService.isSupportedMobTypeForGameTest(EntityTypes.CAVE_SPIDER)
                        && DungeonMobService.isSupportedMobTypeForGameTest(EntityTypes.WITHER_SKELETON),
                "Drowned and Creeper are excluded; Spider, Cave Spider, and Wither Skeleton are active roster members.");
        creeper.discard();
        helper.succeed();
    }

    @GameTest
    public void dungeonCompletedCellStampsCanBeRetiredWithoutTouchingSpawnCore(GameTestHelper helper) {
        DungeonSavedData data = DungeonSavedData.get(helper.getLevel());
        data.markSpawnRoomInitialized();
        data.stampCell(4, 4);
        helper.assertTrue(data.cellStamp(0, 0) == data.sessionId()
                        && data.cellStamp(4, 4) == data.sessionId(),
                "The permanent spawn core and newly generated cells must both be considered current.");
        data.removeCellStamps(Set.of(DungeonSavedData.packCell(4, 4)));
        helper.assertTrue(data.cellStamp(4, 4) != data.sessionId()
                        && data.cellStamp(0, 0) == data.sessionId()
                        && !data.cellSessionStamps().containsKey(DungeonSavedData.packCell(4, 4)),
                "Completed reset cells must be retired while the permanent spawn core stays current.");
        helper.succeed();
    }

    @GameTest
    public void dungeonDepthResetsOnExitAndKeepsMarketplaceMultiplier(GameTestHelper helper) {
        ServerLevel dungeon = helper.getLevel();
        DungeonSavedData data = DungeonSavedData.get(dungeon);
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        data.beginExploration(first);
        data.beginExploration(second);
        data.setDepthProgress(first, 4, 9, 0.0D);
        data.setDepthMultiplier(first, 2.0D);
        helper.assertTrue(data.getDepthProgress(first).level() == 4
                        && data.getDepthProgress(first).points() == 9
                        && data.getDepthProgress(first).traveledBlocks() == 0.0D
                        && data.getDepth(second) == 1,
                "Each player's exploration progress must be independent.");
        data.resetExploration(first);
        helper.assertTrue(data.getDepth(first) == 1 && data.getDepthProgress(first).points() == 0
                        && data.getDepthProgress(first).traveledBlocks() == 0.0D
                        && data.getDepthMultiplier(first) == 2.0D,
                "Leaving the Dungeon must reset earned Depth while preserving the purchased multiplier.");
        helper.assertTrue(data.setDepth(first, 18) && !data.setDepth(first, 18),
                "Marketplace Depth update hooks must mark data dirty only when the value changes.");
        helper.succeed();
    }

    @GameTest
    public void dungeonDepthAwardsPointsFromKillsAndUsesApprovedCurve(GameTestHelper helper) {
        ServerLevel dungeon = helper.getLevel();
        UUID id = UUID.randomUUID();
        DungeonSavedData data = DungeonSavedData.get(dungeon);
        data.beginExploration(id);
        var progress = DungeonProgressionService.addKillPointsForGameTest(dungeon, id, 7);
        helper.assertTrue(progress.level() == 1 && progress.points() == 7 && progress.traveledBlocks() == 0.0D,
                "Kill-earned Depth Points remain independent when no distance milestone has been reached.");
        progress = DungeonProgressionService.addKillPointsForGameTest(dungeon, id, 1);
        helper.assertTrue(progress.level() == 2 && progress.points() == 0,
                "Eight kill-earned points must advance Depth 1 to Depth 2.");
        helper.assertTrue(DungeonProgressionService.pointsRequiredForDepthForGameTest(1) == 8
                        && DungeonProgressionService.pointsRequiredForDepthForGameTest(2) == 12
                        && DungeonProgressionService.pointsRequiredForDepthForGameTest(3) == 18
                        && DungeonProgressionService.pointsRequiredForDepthForGameTest(4) == 26
                        && DungeonProgressionService.pointsRequiredForDepthForGameTest(5) == 35
                        && DungeonProgressionService.pointsRequiredForDepthForGameTest(6) == 45
                        && DungeonProgressionService.pointsRequiredForDepthForGameTest(7) == 57
                        && DungeonProgressionService.pointsRequiredForDepthForGameTest(8) == 71
                        && DungeonProgressionService.pointsRequiredForDepthForGameTest(9) == 86
                        && DungeonProgressionService.pointsRequiredForDepthForGameTest(10) == 102,
                "Depth Point requirements must follow the approved increasing curve.");
        String label = DungeonProgressionService.formatHudForGameTest(4, 9, 65.0D, 1.0D);
        helper.assertTrue(label.equals("Depth 4 | Depth Points 9/26")
                        && !label.contains("Distance") && !label.contains("Blocks"),
                "Dungeon progression presentation must omit all travel-distance and block counters.");
        helper.assertTrue(data.setDepthMultiplier(id, 2.0D) && data.getDepthMultiplier(id) == 2.0D,
                "The existing Marketplace multiplier value remains persisted without restoring block-distance progression.");
        helper.succeed();
    }

    @GameTest
    public void dungeonDistanceProgressAwardsOnlyNewHundredBlockRadialMilestones(GameTestHelper helper) {
        ServerLevel dungeon = helper.getLevel();
        UUID id = UUID.randomUUID();
        DungeonSavedData data = DungeonSavedData.get(dungeon);
        data.beginExploration(id);
        data.setDepthMultiplier(id, 10.0D);

        var progress = DungeonProgressionService.awardDistanceProgressForGameTest(dungeon, id, 99.9D);
        helper.assertTrue(progress.points() == 0 && progress.traveledBlocks() == 0.0D,
                "No distance point is awarded before the first 100-block milestone.");
        progress = DungeonProgressionService.awardDistanceProgressForGameTest(dungeon, id, 100.0D);
        helper.assertTrue(progress.points() == 1 && progress.traveledBlocks() == 100.0D,
                "The first new 100-block radial milestone awards one Depth Point.");
        progress = DungeonProgressionService.awardDistanceProgressForGameTest(dungeon, id, 299.9D);
        helper.assertTrue(progress.points() == 2 && progress.traveledBlocks() == 200.0D,
                "Crossing two additional 100-block boundaries awards only the newly reached milestone.");
        progress = DungeonProgressionService.awardDistanceProgressForGameTest(dungeon, id, 150.0D);
        helper.assertTrue(progress.points() == 2 && progress.traveledBlocks() == 200.0D,
                "Backtracking cannot reduce the saved personal distance record or award duplicate points.");
        progress = DungeonProgressionService.awardDistanceProgressForGameTest(dungeon, id, 300.0D);
        helper.assertTrue(progress.points() == 3 && progress.traveledBlocks() == 300.0D,
                "A new maximum radial distance awards exactly one additional point.");
        progress = DungeonProgressionService.addKillPointsForGameTest(dungeon, id, 4);
        helper.assertTrue(progress.points() == 7 && progress.traveledBlocks() == 300.0D,
                "Kill-earned points stack with distance points without resetting the distance record.");
        progress = DungeonProgressionService.awardDistanceProgressForGameTest(dungeon, id, 1_500.0D);
        helper.assertTrue(progress.traveledBlocks() == 1_500.0D,
                "Distance records beyond 1,000 blocks must persist without the old storage cap.");
        helper.assertTrue(data.getDepthMultiplier(id) == 10.0D
                        && DungeonProgressionService.DISTANCE_PROGRESS_BLOCK_INTERVAL == 100,
                "Distance rewards stay fixed at one point per 100 blocks and do not double-apply the Marketplace multiplier.");
        helper.succeed();
    }

    @GameTest
    public void enchantmentUpgradeTransactionIsAtomicAndPreservesEquipmentComponents(GameTestHelper helper) {
        ResourceKey<Enchantment> protection = ResourceKey.create(Registries.ENCHANTMENT,
                Identifier.fromNamespaceAndPath("minecraft", "protection"));
        EnchantmentUpgradeService.registerRecipe(new EnchantmentUpgradeService.UpgradeRecipe(
                protection, 1, 2, Ingredient.of(Items.IRON_HELMET), Ingredient.of(Items.DIAMOND), Ingredient.of(Items.AMETHYST_SHARD), 3));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getAbilities().instabuild = false;
        player.experienceLevel = 10;

        ItemStack target = new ItemStack(Items.IRON_HELMET);
        target.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Upgrade Test Helm"));
        target.set(DataComponents.DAMAGE, 7);
        Holder<Enchantment> holder = helper.getLevel().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(protection);
        ItemEnchantments.Mutable enchants = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchants.set(holder, 1);
        target.set(DataComponents.ENCHANTMENTS, enchants.toImmutable());

        SimpleContainer input = new SimpleContainer(4);
        input.setItem(0, target);
        input.setItem(1, new ItemStack(Items.DIAMOND));
        input.setItem(2, new ItemStack(Items.IRON_INGOT));
        input.setItem(3, new ItemStack(Items.AMETHYST_SHARD));
        boolean upgraded = EnchantmentUpgradeService.tryUpgrade(player, input, protection);
        ItemStack result = input.getItem(0);
        helper.assertTrue(upgraded && ArcaneVaultEnchantmentLevels.getLevel(result, protection) == 2,
                "A valid transaction upgrades exactly one level of the selected enchantment.");
        helper.assertTrue(result.get(DataComponents.CUSTOM_NAME) != null
                        && result.get(DataComponents.CUSTOM_NAME).getString().equals("Upgrade Test Helm")
                        && result.getOrDefault(DataComponents.DAMAGE, 0) == 7,
                "The transaction must preserve unrelated custom name and durability components.");
        helper.assertTrue(input.getItem(1).isEmpty() && input.getItem(2).isEmpty() && input.getItem(3).isEmpty()
                        && player.experienceLevel == 7,
                "A successful transaction consumes exactly one of each material and the configured XP levels.");

        helper.assertTrue(EnchantmentUpgradeService.resolveEquipmentMaterial(new ItemStack(Items.SHEARS))
                        .map(material -> material.test(new ItemStack(Items.IRON_INGOT))).orElse(false)
                        && EnchantmentUpgradeService.resolveEquipmentMaterial(new ItemStack(Items.FISHING_ROD))
                        .map(material -> material.test(new ItemStack(Items.STRING))).orElse(false)
                        && EnchantmentUpgradeService.resolveEquipmentMaterial(new ItemStack(Items.ELYTRA)).isEmpty(),
                "Shears and Fishing Rod use explicit substitutes; unknown equipment fails closed.");
        helper.succeed();
    }

    @GameTest
    public void enchantmentUpgradeInsufficientXpDoesNotConsumeAnyInput(GameTestHelper helper) {
        ResourceKey<Enchantment> protection = ResourceKey.create(Registries.ENCHANTMENT,
                Identifier.fromNamespaceAndPath("minecraft", "protection"));
        EnchantmentUpgradeService.registerRecipe(new EnchantmentUpgradeService.UpgradeRecipe(
                protection, 1, 2, Ingredient.of(Items.IRON_HELMET), Ingredient.of(Items.DIAMOND), Ingredient.of(Items.AMETHYST_SHARD), 3));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getAbilities().instabuild = false;
        player.experienceLevel = 2;
        ItemStack target = new ItemStack(Items.IRON_HELMET);
        Holder<Enchantment> holder = helper.getLevel().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(protection);
        ItemEnchantments.Mutable enchants = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchants.set(holder, 1);
        target.set(DataComponents.ENCHANTMENTS, enchants.toImmutable());
        SimpleContainer input = new SimpleContainer(4);
        input.setItem(0, target);
        input.setItem(1, new ItemStack(Items.DIAMOND));
        input.setItem(2, new ItemStack(Items.IRON_INGOT));
        input.setItem(3, new ItemStack(Items.AMETHYST_SHARD));

        boolean upgraded = EnchantmentUpgradeService.tryUpgrade(player, input, protection);
        helper.assertTrue(!upgraded && ArcaneVaultEnchantmentLevels.getLevel(input.getItem(0), protection) == 1
                        && input.getItem(1).getCount() == 1 && input.getItem(2).getCount() == 1
                        && input.getItem(3).getCount() == 1 && player.experienceLevel == 2,
                "Insufficient XP must reject the transaction without changing the equipment, materials or XP.");
        helper.succeed();
    }

    @GameTest
    public void dungeonSafeAreaGridAndProtectionArePersistentAndScoped(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = DungeonSafeAreaService.gridOriginForGameTest(1, 0);
        helper.assertTrue(DungeonSafeAreaService.gridSpacingForGameTest() == 500
                        && DungeonSafeAreaService.gridAnchorForGameTest(1, 0)
                        .equals(DungeonGenerator.GRID_ORIGIN.offset(500, 0, 0)),
                "Regular Safe Areas must keep 500-block logical anchors from Dungeon spawn.");
        BlockPos exit = origin.offset(4, 1, 4);
        level.setBlock(exit, Blocks.CRYING_OBSIDIAN.defaultBlockState(), 3);
        DungeonSafeAreaService.recordAreaForGameTest(level, 1, 0, origin,
                new Vec3i(27, 9, 27), List.of(), List.of(), List.of(exit));
        helper.assertTrue(DungeonSafeAreaService.isInsideSafeArea(level, exit)
                        && DungeonSafeAreaService.isExitBlock(level, exit)
                        && !DungeonSafeAreaService.isInsideSafeArea(level, origin.offset(28, 1, 4)),
                "Safe Area bounds and its authored Crying Obsidian exit must be tracked precisely.");
        helper.assertTrue(DungeonSafeAreaService.isTemplateAlignedToGridForGameTest(origin, new Vec3i(27, 9, 27))
                        && !DungeonSafeAreaService.isTemplateAlignedToGridForGameTest(origin.offset(1, 0, 0),
                        new Vec3i(27, 9, 27)),
                "A 27x9x27 Safe Area must occupy exactly 3x1x3 aligned 9x9x9 cells.");
        DungeonGenerationQueue.clearForGameTest(level);
        int surroundingGroups = DungeonGenerationQueue.enqueueSafeAreaSurroundingsForGameTest(level, 1, 0);
        helper.assertTrue(surroundingGroups == 8 && DungeonGenerationQueue.pendingCountForGameTest(level) == 8,
                "The 5x5 cell ring around a 3x3 Safe Area must queue its eight surrounding 2x2 groups.");
        helper.assertTrue(!DungeonBlockProtectionService.shouldBlockPlayerMutationForGameTest(true, true)
                        && DungeonBlockProtectionService.shouldBlockPlayerMutationForGameTest(true, false),
                "Players may place/break blocks only inside a recorded Safe Area.");
        int cellX = Math.floorDiv(origin.getX() - DungeonGenerator.GRID_ORIGIN.getX() + 4, DungeonGenerator.CELL_SIZE);
        int cellZ = Math.floorDiv(origin.getZ() - DungeonGenerator.GRID_ORIGIN.getZ() + 4, DungeonGenerator.CELL_SIZE);
        helper.assertTrue(DungeonSafeAreaService.isGridCellProtected(level, cellX, cellZ)
                        && DungeonSafeAreaService.intersectsGroup(level, cellX, cellZ),
                "The room generator must treat Safe Area cells and overlapping large-room groups as permanent.");
        helper.succeed();
    }

    @GameTest
    public void dungeonSafeAreaTrapdoorsStayClosedAndCampfireRecoveryDoesNotStack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = DungeonSafeAreaService.gridOriginForGameTest(2, 0);
        BlockPos trapdoor = origin.offset(2, 1, 2);
        BlockPos campfireA = origin.offset(4, 1, 4);
        BlockPos campfireB = origin.offset(5, 1, 4);
        DungeonSafeAreaService.recordAreaForGameTest(level, 2, 0, origin,
                new Vec3i(27, 9, 27), List.of(trapdoor), List.of(campfireA, campfireB), List.of());
        level.setBlock(trapdoor, Blocks.BIRCH_TRAPDOOR.defaultBlockState()
                .setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, true), 3);
        DungeonSafeAreaService.enforceTrapdoorsForGameTest(level);
        helper.assertTrue(!level.getBlockState(trapdoor).getValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN),
                "Recorded Birch Trapdoors must be forced closed.");

        level.setBlock(campfireA, Blocks.CAMPFIRE.defaultBlockState(), 3);
        level.setBlock(campfireB, Blocks.CAMPFIRE.defaultBlockState(), 3);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(campfireA.getX() + 0.5D, campfireA.getY() + 1.0D, campfireA.getZ() + 0.5D);
        player.setHealth(10.0F);
        player.getFoodData().setFoodLevel(10);
        player.getFoodData().setSaturation(5.0F);
        DungeonSafeAreaService.tickCampfireRecoveryForGameTest(player, 0L);
        DungeonSafeAreaService.tickCampfireRecoveryForGameTest(player, 199L);
        helper.assertTrue(player.getHealth() == 10.0F && player.getFoodData().getFoodLevel() == 10,
                "Campfire recovery must wait for the full ten-second interval.");
        DungeonSafeAreaService.tickCampfireRecoveryForGameTest(player, 200L);
        helper.assertTrue(player.getHealth() == 12.0F && player.getFoodData().getFoodLevel() == 12
                        && player.getFoodData().getSaturationLevel() == 7.0F,
                "One campfire pulse restores two HP, two hunger and two saturation.");
        DungeonSafeAreaService.tickCampfireRecoveryForGameTest(player, 200L);
        helper.assertTrue(player.getHealth() == 12.0F && player.getFoodData().getFoodLevel() == 12,
                "Multiple nearby campfires must not stack recovery pulses.");
        helper.succeed();
    }

    @GameTest
    public void dungeonNameplateShowsCurrentHealthArmorAndVanillaNameOnlyOnTarget(GameTestHelper helper) {
        Mob mob = EntityTypes.HUSK.create(helper.getLevel(), EntitySpawnReason.EVENT);
        helper.assertTrue(mob != null, "The Dungeon nameplate fixture must be created.");
        if (mob == null) return;
        mob.getAttribute(Attributes.ARMOR).setBaseValue(6.0D);
        mob.setHealth(13.5F);
        String stats = DungeonMobService.formatNameplateStatsForGameTest(mob);
        helper.assertTrue(stats.contains("♥ 13.5") && stats.contains("⛨ 6"),
                "The secondary nameplate row must display current HP and armor points.");
        helper.assertTrue(!DungeonMobService.shouldShowVanillaNameplateForDungeonMob(mob, false)
                        && !DungeonMobService.shouldShowVanillaNameplateForDungeonMob(mob, true),
                "Vanilla mob-name text must stay hidden even when crosshair-targeted to prevent duplicate labels.");
        helper.succeed();
    }

    @GameTest
    public void dungeonMobKillsAwardPersonalDepthPointsByRarityLevelAndTraits(GameTestHelper helper) {
        helper.assertTrue(DungeonMobService.depthPointsForKillForGameTest(10, "COMMON", 0) == 2
                        && DungeonMobService.depthPointsForKillForGameTest(20, "RARE", 2) == 7
                        && DungeonMobService.depthPointsForKillForGameTest(30, "EPIC", 3) == 11
                        && DungeonMobService.depthPointsForKillForGameTest(50, "MYTHIC", 4) == 21,
                "Kill rewards must combine rarity base points, one point per ten Mob Levels, and one per Trait.");

        ServerLevel dungeon = helper.getLevel();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        DungeonSavedData data = DungeonSavedData.get(dungeon);
        data.beginExploration(first);
        data.beginExploration(second);
        data.setDepthProgress(first, 1, 0, 200.0D);
        var progress = DungeonProgressionService.addKillPointsForGameTest(dungeon, first, 4);
        helper.assertTrue(progress.level() == 1 && progress.points() == 4
                        && progress.traveledBlocks() == 200.0D && data.getDepth(second) == 1,
                "Kill-earned points must remain personal and preserve the player's distance milestone.");
        progress = DungeonProgressionService.addKillPointsForGameTest(dungeon, first, 4);
        helper.assertTrue(progress.level() == 2 && progress.points() == 0
                        && progress.traveledBlocks() == 200.0D && data.getDepth(second) == 1,
                "Eight total Depth Points must level up only the credited player without resetting distance.");
        helper.succeed();
    }

    @GameTest
    public void dungeonDepthMarketplaceHookAndPersonalHudRefresh(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ServerLevel dungeon = helper.getLevel();
        UUID id = player.getUUID();
        helper.assertTrue(DungeonProgressionService.setDepth(dungeon, id, 7),
                "Marketplace must be able to set this player's persisted Dungeon Depth.");
        helper.assertTrue(DungeonProgressionService.getDepth(dungeon, id) == 7
                        && DungeonProgressionService.addDepth(dungeon, id, 3) == 10,
                "Marketplace read and additive update hooks must use the same per-player value.");
        DungeonProgressionService.updateHudForGameTest(player, 10);
        helper.assertTrue(DungeonProgressionService.shownDepthForGameTest(id) == 10
                        && DungeonProgressionService.hasBossBarForGameTest(id)
                        && DungeonProgressionService.shownHudForGameTest(id).startsWith("Depth 10 |"),
                "The Dungeon Boss Bar must refresh this player's Depth independently.");
        DungeonProgressionService.onDisconnect(player);
        helper.assertTrue(!DungeonProgressionService.hasBossBarForGameTest(id),
                "The Dungeon Boss Bar must be removed when the player exits or disconnects.");
        helper.succeed();
    }

    @GameTest
    public void dungeonDepthAdminCommandHasPermissionAndBoundedPlayerArguments(GameTestHelper helper) {
        com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack> dispatcher =
                new com.mojang.brigadier.CommandDispatcher<>();
        DungeonService.registerCommandsForGameTest(dispatcher);
        var root = dispatcher.getRoot().getChild("arcanevault");
        var dungeon = root == null ? null : root.getChild("dungeon");
        var depth = dungeon == null ? null : dungeon.getChild("depth");
        var add = depth == null ? null : depth.getChild("add");
        helper.assertTrue(add != null && add.getChild("player") != null
                        && add.getChild("player").getChild("amount") != null,
                "The admin command must expose /arcanevault dungeon depth add <player> <amount>.");
        helper.assertTrue(DungeonService.depthCommandMaximumForGameTest() == 1_000_000,
                "The additive testing command must bound input to a safe positive integer.");
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        UUID id = player.getUUID();
        DungeonSavedData saved = DungeonSavedData.get(helper.getLevel());
        saved.setDepth(id, 3);
        int next = DungeonProgressionService.addDepth(helper.getLevel(), id, 4);
        helper.assertTrue(next == 7 && DungeonProgressionService.getDepth(helper.getLevel(), id) == 7,
                "The command's additive update path must use the same persisted per-player Depth progression.");
        helper.succeed();
    }

    @GameTest
    public void dungeonBossBarUsesDepthAndPointsWithoutDistance(GameTestHelper helper) {
        String actual = DungeonProgressionService.formatHudForGameTest(
                new DungeonSavedData.DepthProgress(4, 9, 65.0D), 1.0D);
        helper.assertTrue(actual.equals("Depth 4 | Depth Points 9/26")
                        && !actual.contains("Distance") && !actual.contains("Blocks"),
                "The Dungeon Boss Bar content must show Depth and kill points without travel-distance data.");
        helper.succeed();
    }

    @GameTest
    public void dungeonRecoveryChestFacesOpenSpawnAreaAndHasNonBlockingLabel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonRecoveryService.beginGameTestCapture(level);
        try {
            helper.assertTrue(DungeonGenerator.ensureStaticSpawnRoom(level),
                    "The permanent spawn-room core must exist before placing recovery access.");
            UUID owner = UUID.randomUUID();
            DungeonRecoverySavedData.get(level).addRecoveryItems(owner, List.of(new ItemStack(Items.DIAMOND)));
            BlockPos chest = DungeonRecoveryService.ensureRecoveryChest(level);
            helper.assertTrue(chest != null && DungeonRecoveryService.isRecoveryChest(level, chest),
                    "Recovery access must be placed as a chest inside the permanent spawn core.");
            net.minecraft.core.Direction facing = level.getBlockState(chest).getValue(
                    net.minecraft.world.level.block.ChestBlock.FACING);
            BlockPos standing = chest.relative(facing);
            helper.assertTrue(facing == DungeonRecoveryService.facingOpenAreaForGameTest(level, chest)
                            && level.getBlockState(standing).isAir()
                            && level.getBlockState(standing.above()).isAir()
                            && level.getBlockState(standing.below()).isSolidRender(),
                    "The chest front must face a clear player-access side with floor and two-block headroom.");
            helper.assertTrue(level.getBlockState(chest.above()).isAir()
                            && DungeonRecoveryService.hasRecoveryLabelForGameTest(level, chest)
                            && DungeonRecoveryService.recoveryLabelCountForGameTest(level, chest) == 1,
                    "A single floating Recovery Chest label must appear above the chest without occupying its lid space.");
            helper.assertTrue(DungeonRecoveryService.isRecoveryChest(level, chest),
                    "The oriented and labelled access block must remain the registered personal Recovery Chest.");
        } finally {
            DungeonRecoveryService.endGameTestCapture(level);
        }
        helper.succeed();
    }

    @GameTest(maxTicks = 1200)
    public void dungeonRecoveryChestCapturesInventoryAtVanillaDeathGateAndPersistsAcrossReset(GameTestHelper helper) {
        ServerLevel dungeon = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        UUID owner = player.getUUID();
        BlockPos playerDeathPos = helper.absolutePos(new BlockPos(1, 2, 1));
        player.setPos(playerDeathPos.getX() + 0.5D, playerDeathPos.getY(), playerDeathPos.getZ() + 0.5D);
        DungeonRecoveryService.beginGameTestCapture(dungeon);
        try {
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.getAbilities().instabuild = false;
        player.getAbilities().invulnerable = false;
        dungeon.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY, false, dungeon.getServer());
        helper.assertTrue(!player.getAbilities().instabuild && !player.getAbilities().invulnerable
                        && !dungeon.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY),
                "The death fixture must use a vulnerable survival player with vanilla death drops enabled.");
        player.getInventory().setItem(1, new ItemStack(Items.DIAMOND, 7));
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        boolean totemPreventedDeath = ((com.usuup.arcanevault.mixin.LivingEntityTotemProtectionInvoker) (Object) player)
                .arcanevault$invokeCheckTotemDeathProtection(dungeon.damageSources().generic());
        helper.assertTrue(!totemPreventedDeath && player.isAlive(),
                "A death without a Totem must pass the vanilla death gate and invoke inventory capture.");

        List<ItemStack> recovered = DungeonRecoverySavedData.get(dungeon).getRecoveryItems(owner);
        helper.assertTrue(recovered.stream().anyMatch(stack -> stack.is(Items.DIAMOND) && stack.getCount() == 7)
                        && recovered.stream().anyMatch(stack -> stack.is(Items.DIAMOND_SWORD))
                        && recovered.stream().anyMatch(stack -> stack.is(Items.DIAMOND_HELMET))
                        && recovered.stream().anyMatch(stack -> stack.is(Items.SHIELD)),
                "A real Dungeon death must preserve main inventory, equipped armor, and offhand contents.");
        boolean inventoryEmpty = true;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (!player.getInventory().getItem(slot).isEmpty()) inventoryEmpty = false;
        }
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND}) {
            if (!player.getItemBySlot(slot).isEmpty()) inventoryEmpty = false;
        }
        helper.assertTrue(inventoryEmpty,
                "Captured items must be removed before vanilla death drops can duplicate them.");
        AABB deathArea = player.getBoundingBox().inflate(4.0D);
        int itemEntitiesBeforeVanillaDrop = dungeon.getEntitiesOfClass(ItemEntity.class, deathArea, ItemEntity::isAlive).size();
        ((com.usuup.arcanevault.mixin.LivingEntityTotemProtectionInvoker) (Object) player)
                .arcanevault$invokeDropAllDeathLoot(dungeon, dungeon.damageSources().generic());
        int itemEntitiesAfterVanillaDrop = dungeon.getEntitiesOfClass(ItemEntity.class, deathArea, ItemEntity::isAlive).size();
        helper.assertTrue(itemEntitiesAfterVanillaDrop == itemEntitiesBeforeVanillaDrop,
                "Vanilla's real death-drop routine must not create loose items after Recovery Chest capture.");

        DungeonSavedData.get(dungeon).markSpawnRoomInitialized();
        ServerPlayer protectedPlayer = helper.makeMockServerPlayerInLevel();
        protectedPlayer.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        protectedPlayer.getAbilities().instabuild = false;
        protectedPlayer.getAbilities().invulnerable = false;
        protectedPlayer.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        protectedPlayer.getInventory().setItem(1, new ItemStack(Items.EMERALD, 3));
        boolean totemPrevented = ((com.usuup.arcanevault.mixin.LivingEntityTotemProtectionInvoker) (Object) protectedPlayer)
                .arcanevault$invokeCheckTotemDeathProtection(dungeon.damageSources().generic());
        helper.assertTrue(totemPrevented
                        && DungeonRecoverySavedData.get(dungeon).getRecoveryItems(protectedPlayer.getUUID()).isEmpty()
                        && protectedPlayer.getInventory().getItem(1).is(Items.EMERALD),
                "A Totem that prevents death must not move the player's remaining inventory into Recovery Chest.");

        BlockPos chestCandidate = DungeonGenerator.GRID_ORIGIN.offset(5, 1, 5);
        dungeon.setBlock(chestCandidate.below(), Blocks.STONE.defaultBlockState(), 3);
        dungeon.setBlock(chestCandidate, Blocks.AIR.defaultBlockState(), 3);
        dungeon.setBlock(chestCandidate.above(), Blocks.AIR.defaultBlockState(), 3);
        DungeonRecoverySavedData.get(dungeon).setChestPosition(chestCandidate);
        DungeonRecoveryService.ensureRecoveryChest(dungeon);
        BlockPos chest = DungeonRecoverySavedData.get(dungeon).getChestPosition();
        helper.assertTrue(chest != null && DungeonGenerator.isStaticSpawnRoomPosition(chest)
                        && DungeonRecoveryService.isRecoveryChest(dungeon, chest)
                        && DungeonRecoveryService.isRecoveryChest(dungeon, chest),
                "The Recovery Chest access block must be placed inside the permanent spawn-room core.");
        DungeonRecoveryContainer personal = new DungeonRecoveryContainer(dungeon, owner);
        boolean personalItemsPresent = false;
        for (int slot = 0; slot < personal.getContainerSize(); slot++) {
            ItemStack stack = personal.getItem(slot);
            if (stack.is(Items.DIAMOND) || stack.is(Items.DIAMOND_SWORD)
                    || stack.is(Items.DIAMOND_HELMET) || stack.is(Items.SHIELD)) personalItemsPresent = true;
        }
        helper.assertTrue(personalItemsPresent,
                "The owner's personal Recovery Chest menu must load the captured inventory.");
        helper.assertTrue(new DungeonRecoveryContainer(dungeon, UUID.randomUUID()).isEmpty(),
                "A different player UUID must never see the owner's recovered items.");

        boolean resetComplete = DungeonResetService.clearCellForGameTest(dungeon, 0, 0);
        helper.assertTrue(resetComplete && DungeonRecoveryService.isRecoveryChest(dungeon, chest)
                        && DungeonRecoverySavedData.get(dungeon).hasRecoveryItems(owner),
                "Dungeon session reset must preserve the permanent Recovery Chest and its separate persistent stash.");
        } finally {
            DungeonRecoveryService.endGameTestCapture(dungeon);
        }
        helper.succeed();
    }

    @GameTest
    public void dungeonRecoveryChestPreservesOverflowAndFullInventoryItems(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID owner = UUID.randomUUID();
        DungeonRecoverySavedData saved = DungeonRecoverySavedData.get(level);
        ArrayList<ItemStack> initialDeath = new ArrayList<>();
        for (int i = 0; i < 60; i++) initialDeath.add(new ItemStack(Items.DIAMOND, i + 1));
        saved.addRecoveryItems(owner, initialDeath);
        saved.addRecoveryItems(owner, List.of(new ItemStack(Items.EMERALD, 2)));

        DungeonRecoveryContainer page = new DungeonRecoveryContainer(level, owner);
        helper.assertTrue(page.getContainerSize() == 54 && page.overflowStackCount() == 7,
                "A 54-slot Recovery Chest page must retain every additional stack as persistent overflow.");

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        for (int slot = 0; slot < 36; slot++) player.getInventory().setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        ChestMenu menu = ChestMenu.sixRows(1, player.getInventory(), page);
        ItemStack blockedMove = menu.quickMoveStack(player, 0);
        helper.assertTrue(blockedMove.isEmpty() && !page.getItem(0).isEmpty(),
                "Shift-clicking into a full player inventory must leave the Recovery Chest stack untouched.");

        player.getInventory().setItem(0, ItemStack.EMPTY);
        ItemStack successfulMove = menu.quickMoveStack(player, 0);
        helper.assertTrue(!successfulMove.isEmpty() && page.getItem(0).isEmpty(),
                "A stack must move normally once the player has an available inventory slot.");
        for (int slot = 1; slot < page.getContainerSize(); slot++) page.setItem(slot, ItemStack.EMPTY);

        List<ItemStack> remaining = saved.getRecoveryItems(owner);
        helper.assertTrue(remaining.size() == 7
                        && remaining.get(0).is(Items.DIAMOND) && remaining.get(0).getCount() == 55
                        && remaining.stream().anyMatch(stack -> stack.is(Items.EMERALD) && stack.getCount() == 2),
                "Removing the visible page must retain the hidden overflow and items appended by repeated deaths.");
        DungeonRecoveryContainer nextPage = new DungeonRecoveryContainer(level, owner);
        helper.assertTrue(nextPage.overflowStackCount() == 0 && nextPage.getItem(0).getCount() == 55,
                "Closing and reopening after clearing the visible page must reveal the next stored stacks.");
        UUID other = UUID.randomUUID();
        saved.addRecoveryItems(other, List.of(new ItemStack(Items.GOLD_INGOT, 1)));
        helper.assertTrue(saved.getRecoveryItems(other).size() == 1 && saved.getRecoveryItems(owner).size() == 7,
                "Recovery Chest contents must remain isolated by player UUID.");
        helper.succeed();
    }

    @GameTest
    public void dungeonDepthAndHudRemainIsolatedBetweenPlayers(GameTestHelper helper) {
        ServerLevel dungeon = helper.getLevel();
        ServerPlayer first = helper.makeMockServerPlayerInLevel();
        ServerPlayer second = helper.makeMockServerPlayerInLevel();
        UUID firstId = first.getUUID();
        UUID secondId = second.getUUID();
        DungeonSavedData saved = DungeonSavedData.get(dungeon);
        saved.beginExploration(firstId);
        saved.beginExploration(secondId);
        saved.setDepthProgress(firstId, 3, 4, 0.0D);
        saved.setDepthProgress(secondId, 7, 12, 0.0D);

        DungeonProgressionService.refreshHudForGameTest(first);
        DungeonProgressionService.refreshHudForGameTest(second);
        String firstInitial = DungeonProgressionService.shownHudForGameTest(firstId);
        String secondInitial = DungeonProgressionService.shownHudForGameTest(secondId);
        helper.assertTrue(DungeonProgressionService.hasIndependentHudForGameTest(firstId, secondId),
                "Each Dungeon player must receive an independent personal HUD state.");
        helper.assertTrue(firstInitial.startsWith("Depth 3 | Depth Points 4/18 | Time ")
                        && secondInitial.startsWith("Depth 7 | Depth Points 12/57 | Time ")
                        && DungeonProgressionService.hasBossBarForGameTest(firstId)
                        && DungeonProgressionService.hasBossBarForGameTest(secondId),
                "Each player must receive an independent Dungeon Boss Bar with no distance counter.");

        saved.setDepthProgress(firstId, 4, 1, 0.0D);
        DungeonProgressionService.refreshHudForGameTest(first);
        helper.assertTrue(DungeonProgressionService.shownHudForGameTest(firstId)
                        .startsWith("Depth 4 | Depth Points 1/26 | Time ")
                        && DungeonProgressionService.shownHudForGameTest(secondId).equals(secondInitial)
                        && saved.getDepthProgress(secondId).level() == 7
                        && saved.getDepthProgress(secondId).points() == 12
                        && saved.getDepthProgress(secondId).traveledBlocks() == 0.0D,
                "Updating one player's progression must not overwrite another player's personal HUD state.");
        DungeonProgressionService.onDisconnect(first);
        DungeonProgressionService.onDisconnect(second);
        helper.succeed();
    }

    @GameTest(maxTicks = 1200)
    public void dungeonCheckingReleasesAtExactly600TicksWithoutWaitingForBackgroundWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spawn = new BlockPos(0, 64, 0);
        BlockPos chestPos = new BlockPos(2, 64, 2);
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
        net.minecraft.world.Container chest = (net.minecraft.world.Container) level.getBlockEntity(chestPos);
        chest.setItem(0, new ItemStack(Items.DIAMOND));

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        DungeonGenerationQueue.clearForGameTest(level);
        DungeonGenerationQueue.startForGameTest(level, 4, 4);
        DungeonService.beginCheckingForGameTest(player, level, spawn);
        long start = level.getGameTime();
        helper.assertTrue(DungeonService.entryCheckTicksForGameTest() == 600
                        && DungeonService.checkingDeadlineForGameTest(player) == start + 600L,
                "Checking must use one exact 600-tick deadline.");

        helper.runAfterDelay(599, () -> {
            DungeonService.tickCheckingPlayerForGameTest(player, level);
            helper.assertTrue(DungeonService.isChecking(player),
                    "The player must remain in Checking until the full 600 ticks have elapsed. now="
                            + level.getGameTime() + ", deadline=" + DungeonService.checkingDeadlineForGameTest(player)
                            + ", remaining=" + DungeonService.rawCheckingRemainingTicksForGameTest(player, level));
            helper.assertTrue(chest.getItem(0).is(Items.DIAMOND),
                    "Checking must not clear or replace existing spawn-room container contents.");
            helper.assertTrue(DungeonGenerationQueue.isActiveForGameTest(level),
                    "A running background room builder must not extend or block the timer.");

            helper.runAfterDelay(1, () -> {
                DungeonService.tickCheckingPlayerForGameTest(player, level);
                helper.assertTrue(!DungeonService.isChecking(player),
                        "The player must be released on the exact 600th tick even while background work remains.");
                helper.assertTrue(chest.getItem(0).is(Items.DIAMOND),
                        "Releasing Checking must preserve existing room loot and containers.");
                helper.assertTrue(DungeonGenerationQueue.isActiveForGameTest(level),
                        "Background generation must remain active after the player is released.");
                DungeonGenerationQueue.clearForGameTest(level);
                helper.succeed();
            });
        });
    }

    @GameTest
    public void dungeonCheckingAllowsMovementAcrossThreeByThreeSpawnRoomsAndClampsOnlyOutside(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        DungeonService.beginCheckingForGameTest(player, level, new BlockPos(0, 64, 0));
        player.setPos(12.5D, 64.0D, 12.5D);
        DungeonService.tickCheckingPlayerForGameTest(player, level);
        helper.assertTrue(Math.abs(player.getX() - 12.5D) < 0.001D
                        && Math.abs(player.getZ() - 12.5D) < 0.001D,
                "The player may move throughout the complete 3x3 grid of authored spawn rooms.");
        player.setPos(14.5D, 64.0D, 0.5D);
        DungeonService.tickCheckingPlayerForGameTest(player, level);
        helper.assertTrue(Math.abs(player.getX() - 0.5D) < 0.001D
                        && Math.abs(player.getZ() - 0.5D) < 0.001D,
                "Only movement outside the 3x3 spawn-room footprint is clamped back to the arrival point.");
        helper.succeed();
    }

    @GameTest
    public void dungeonFogAndAmbientLightUseTheDarkGreenEightyBlockProfile(GameTestHelper helper) {
        float ambientLight = DungeonAtmosphereService.dimensionAmbientLightForGameTest();
        helper.assertTrue(Float.isFinite(ambientLight)
                        && Math.abs(ambientLight - DungeonAtmosphereConfig.AMBIENT_LIGHT) < 0.0001F,
                "Dungeon ambient_light registry value=" + ambientLight + ", expected="
                        + DungeonAtmosphereConfig.AMBIENT_LIGHT + ".");
        helper.assertTrue(DungeonAtmosphereConfig.FOG_COLOR_GREEN > DungeonAtmosphereConfig.FOG_COLOR_RED
                        && DungeonAtmosphereConfig.FOG_COLOR_GREEN > DungeonAtmosphereConfig.FOG_COLOR_BLUE
                        && DungeonAtmosphereConfig.FOG_COLOR_RED < 0.1F
                        && DungeonAtmosphereConfig.FOG_COLOR_GREEN < 0.15F,
                "The Dungeon fog must remain a dark green rather than neutral gray or bright green.");
        helper.assertTrue(DungeonAtmosphereConfig.ENVIRONMENTAL_FOG_END == 80.0F
                        && DungeonAtmosphereConfig.RENDER_DISTANCE_END == 80.0F
                        && DungeonAtmosphereConfig.SKY_END == 80.0F
                        && DungeonAtmosphereConfig.CLOUD_END == 80.0F,
                "Environmental, terrain, sky, and cloud fog must all end at approximately 80 blocks.");
        helper.assertTrue(DungeonAtmosphereService.usesPeriodicPulseForGameTest()
                        && DungeonAtmosphereService.darknessDurationForGameTest() == 200
                        && DungeonAtmosphereService.darknessRefreshIntervalForGameTest() == 100,
                "The atmosphere update must preserve ten-second Darkness with five-second refresh.");
        helper.succeed();
    }

    @GameTest
    public void dungeonMobSnapshotsAreReusedWithinTheSameServerTick(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonMobService.clearSnapshotCacheForGameTest(level);
        int before = DungeonMobService.snapshotRefreshCountForGameTest();
        DungeonMobService.snapshotDungeonMobsForGameTest(level);
        int trackedBefore = DungeonMobService.trackedDungeonMobCountForGameTest(level);
        int afterFirst = DungeonMobService.snapshotRefreshCountForGameTest();
        DungeonMobService.snapshotDungeonMobsForGameTest(level);
        int afterSecond = DungeonMobService.snapshotRefreshCountForGameTest();
        helper.assertTrue(afterFirst == before + 1 && afterSecond == afterFirst,
                "The tracked Dungeon mob snapshot must be built at most once per server tick.");

        Mob managed = EntityTypes.ZOMBIE.spawn(level, helper.absolutePos(new BlockPos(4, 2, 4)),
                net.minecraft.world.entity.EntitySpawnReason.EVENT);
        Mob unmanaged = EntityTypes.SKELETON.spawn(level, helper.absolutePos(new BlockPos(6, 2, 4)),
                net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(managed != null && unmanaged != null, "Snapshot registry fixtures must spawn.");
        DungeonMobService.markDungeonMobForGameTest(managed);
        DungeonMobService.clearSnapshotCacheForGameTest(level);
        List<Mob> trackedSnapshot = DungeonMobService.snapshotDungeonMobsForGameTest(level);
        helper.assertTrue(trackedSnapshot.contains(managed) && !trackedSnapshot.contains(unmanaged)
                        && DungeonMobService.trackedDungeonMobCountForGameTest(level) == trackedBefore + 1,
                "Snapshots must use the managed-mob registry and exclude unrelated vanilla entities.");
        DungeonMobService.unmarkDungeonMobForGameTest(managed);
        DungeonMobService.clearSnapshotCacheForGameTest(level);
        helper.assertTrue(!DungeonMobService.snapshotDungeonMobsForGameTest(level).contains(managed),
                "Unmarked mobs must leave the tracked snapshot without scanning every loaded entity.");
        helper.succeed();
    }

    @GameTest
    public void dungeonRoomMobsWaitUntilCheckingCompletes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        DungeonService.setCheckingForGameTest(player, level);
        helper.assertTrue(!DungeonMobService.maySpawnRoomMobsForGameTest(List.of(player)),
                "Room mob spawning must remain paused while any Dungeon player is still Checking.");
        DungeonService.clearCheckingForGameTest(player);
        helper.assertTrue(DungeonMobService.maySpawnRoomMobsForGameTest(List.of(player)),
                "Room mob spawning may resume after Checking has completed.");
        helper.succeed();
    }

    @GameTest
    public void dungeonMobsCannotEnterPermanentSpawnSafeArea(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonMobService.clearDungeonMobsForGameTest(level);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(50.5D, 64.0D, 0.5D);
        Mob mob = EntityTypes.ZOMBIE.spawn(level, new BlockPos(30, 64, 0), EntitySpawnReason.EVENT);
        helper.assertTrue(mob != null, "The managed Dungeon mob fixture must spawn outside the protected spawn area.");
        DungeonMobService.markDungeonMobForGameTest(mob);
        helper.assertTrue(DungeonMobService.evaluateSpawnSafetyOnceForGameTest(mob, List.of()),
                "The mob must be evaluated as initially outside the permanent spawn safe area.");
        mob.setPos(10.5D, 64.0D, 0.5D);
        Mob unmanaged = EntityTypes.SKELETON.spawn(level, new BlockPos(30, 64, 2), EntitySpawnReason.EVENT);
        helper.assertTrue(unmanaged != null, "The unmanaged vanilla mob fixture must spawn outside the safe area.");
        unmanaged.setPos(10.5D, 64.0D, 2.5D);
        DungeonMobService.tickTrackedDungeonMobsForGameTest(level, List.of(player));
        helper.assertTrue(mob.isRemoved(),
                "A managed Dungeon mob that enters the permanent 24-block spawn safe area must be removed.");
        helper.assertTrue(unmanaged.isRemoved(),
                "An unmanaged vanilla mob must also be removed from the permanent Spawn Safe Room.");
        helper.succeed();
    }

    @GameTest
    public void dungeonSafeZoneRelocatesManagedMobsWithoutDiscardingThem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonMobService.clearDungeonMobsForGameTest(level);
        prepareRelocationRoom(level, 4, 0);
        prepareRelocationRoom(level, 0, 4);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(0.5D, 64.0D, 0.5D);

        Mob nearPlayer = EntityTypes.ZOMBIE.spawn(level, new BlockPos(3, 64, 0), EntitySpawnReason.EVENT);
        Mob nearSpawn = EntityTypes.SKELETON.spawn(level, new BlockPos(3, 64, 3), EntitySpawnReason.EVENT);
        helper.assertTrue(nearPlayer != null && nearSpawn != null, "Safe-zone mob fixtures must spawn.");
        DungeonMobService.markDungeonMobForGameTest(nearPlayer);
        DungeonMobService.markDungeonMobForGameTest(nearSpawn);

        helper.assertTrue(DungeonMobService.relocateIfInsideProtectedSafeZoneForGameTest(nearPlayer, List.of(player))
                        && DungeonMobService.relocateIfInsideProtectedSafeZoneForGameTest(nearSpawn, List.of(player)),
                "Managed mobs inside player/spawn protection must be relocated into valid loaded rooms. nearPlayer="
                        + DungeonMobService.relocationDebugForGameTest(level, nearPlayer, List.of(player))
                        + "; nearSpawn=" + DungeonMobService.relocationDebugForGameTest(level, nearSpawn, List.of(player)));
        helper.assertTrue(nearPlayer.isAlive() && nearSpawn.isAlive()
                        && DungeonMobService.isManagedDungeonMob(nearPlayer)
                        && DungeonMobService.isManagedDungeonMob(nearSpawn)
                        && DungeonMobService.trackedDungeonMobCountForGameTest(level) >= 2,
                "Relocation must preserve both mob entities and their managed-Dungeon tracking identity.");
        helper.assertTrue(nearPlayer.distanceToSqr(player) >= 24.0D * 24.0D
                        && nearSpawn.distanceToSqr(player) >= 24.0D * 24.0D
                        && nearPlayer.distanceToSqr(0.5D, 64.0D, 0.5D) >= 24.0D * 24.0D
                        && nearSpawn.distanceToSqr(0.5D, 64.0D, 0.5D) >= 24.0D * 24.0D,
                "Relocated mobs must remain outside both the player and permanent-spawn 24-block safe zones.");
        helper.succeed();
    }

    @GameTest
    public void dungeonSafeZoneDoesNotRelocateMobsThatSpawnOutsideRadiusWhenPlayerApproaches(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonMobService.clearDungeonMobsForGameTest(level);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(0.5D, 64.0D, 0.5D);
        Mob mob = EntityTypes.ZOMBIE.spawn(level, new BlockPos(30, 64, 0), EntitySpawnReason.EVENT);
        helper.assertTrue(mob != null, "The outside-safe-zone mob fixture must spawn.");
        DungeonMobService.markDungeonMobForGameTest(mob);
        helper.assertTrue(DungeonMobService.evaluateSpawnSafetyOnceForGameTest(mob, List.of(player))
                        && DungeonMobService.hasSpawnSafetyEvaluationTagForGameTest(mob),
                "A mob that spawns outside every protected radius must be permanently marked as evaluated.");
        double spawnX = mob.getX(), spawnZ = mob.getZ();
        player.setPos(15.5D, 64.0D, 0.5D);
        DungeonMobService.tickTrackedDungeonMobsForGameTest(level, List.of(player));
        helper.assertTrue(Math.abs(mob.getX() - spawnX) < 0.001D
                        && Math.abs(mob.getZ() - spawnZ) < 0.001D,
                "Approaching a previously evaluated mob must never trigger repeated safe-zone teleportation.");
        helper.succeed();
    }

    @GameTest
    public void dungeonSafeZoneAuditPreservesContainersAndRelocatesTaggedMobs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonMobService.clearDungeonMobsForGameTest(level);
        prepareRelocationRoom(level, 4, 0);
        BlockPos chestPos = new BlockPos(2, 64, 2);
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
        net.minecraft.world.Container chest = (net.minecraft.world.Container) level.getBlockEntity(chestPos);
        chest.setItem(0, new ItemStack(Items.DIAMOND));

        Mob spawnMob = EntityTypes.ZOMBIE.spawn(level, new BlockPos(10, 64, 0), EntitySpawnReason.EVENT);
        helper.assertTrue(spawnMob != null, "Initial spawn-zone fixture must spawn.");
        DungeonMobService.markDungeonMobForGameTest(spawnMob);
        helper.assertTrue(DungeonMobService.auditInitialSpawnAreaForGameTest(level)
                        && spawnMob.isAlive() && DungeonMobService.isManagedDungeonMob(spawnMob),
                "The spawn audit must relocate managed mobs rather than discarding them. "
                        + DungeonMobService.relocationDebugForGameTest(level, spawnMob, List.of()));
        helper.assertTrue(chest.getItem(0).is(Items.DIAMOND),
                "Safe Spawn validation must never clear authored room containers or loot.");
        helper.succeed();
    }

    @GameTest
    public void dungeonMobDistanceCleanupKeepsMobsNearAnyActivePlayerAndRemovesBeyond100(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer first = helper.makeMockServerPlayerInLevel();
        ServerPlayer second = helper.makeMockServerPlayerInLevel();
        first.setPos(0.5D, 64.0D, 0.5D);
        second.setPos(200.5D, 64.0D, 150.5D);
        Mob mob = EntityTypes.ZOMBIE.spawn(level, new BlockPos(150, 64, 150), EntitySpawnReason.EVENT);
        helper.assertTrue(mob != null, "Distance-cleanup mob fixture must spawn.");
        DungeonMobService.markDungeonMobForGameTest(mob);

        helper.assertTrue(!DungeonMobService.isFartherThan100BlocksFromEveryPlayerForGameTest(
                        mob, List.of(first, second)),
                "A managed mob must remain while it is within 100 blocks of at least one active player.");
        DungeonMobService.tickTrackedDungeonMobsForGameTest(level, List.of(first, second));
        helper.assertTrue(mob.isAlive() && DungeonMobService.isManagedDungeonMob(mob),
                "Distance cleanup must use the nearest active player, not only the first player.");

        second.setPos(251.0D, 64.0D, 150.5D);
        helper.assertTrue(DungeonMobService.isFartherThan100BlocksFromEveryPlayerForGameTest(
                        mob, List.of(first, second)),
                "A mob strictly farther than 100 blocks from every active player must qualify for cleanup.");
        DungeonMobService.tickTrackedDungeonMobsForGameTest(level, List.of(first, second));
        helper.assertTrue(!mob.isAlive()
                        && !DungeonMobService.snapshotDungeonMobsForGameTest(level).contains(mob),
                "A managed mob beyond 100 blocks from every active player must be discarded and untracked.");
        helper.succeed();
    }

    @GameTest
    public void dungeonMobsCannotDamageOrTargetOtherDungeonMobs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        Mob attacker = EntityTypes.ZOMBIE.spawn(level, pos, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        Mob victim = EntityTypes.SKELETON.spawn(level, pos.offset(3, 0, 0),
                net.minecraft.world.entity.EntitySpawnReason.EVENT);
        Mob ordinaryMob = EntityTypes.ZOMBIE.spawn(level, pos.offset(6, 0, 0),
                net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(attacker != null && victim != null && ordinaryMob != null,
                "Friendly-fire fixtures must spawn.");
        DungeonMobService.markDungeonMobForGameTest(attacker);
        DungeonMobService.markDungeonMobForGameTest(victim);

        helper.assertTrue(DungeonMobService.shouldBlockDungeonFriendlyFireForGameTest(victim, attacker, null),
                "A managed Dungeon mob must not damage another managed Dungeon mob.");
        helper.assertTrue(!DungeonMobService.shouldBlockDungeonFriendlyFireForGameTest(victim, ordinaryMob, null),
                "An ordinary non-Dungeon mob must not be classified as Dungeon friendly fire.");
        helper.assertTrue(!DungeonMobService.shouldBlockDungeonFriendlyFireForGameTest(ordinaryMob, attacker, null),
                "Dungeon mobs may still damage valid non-Dungeon targets.");

        var arrow = EntityTypes.ARROW.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(arrow != null, "Projectile friendly-fire fixture must spawn.");
        arrow.setOwner(attacker);
        helper.assertTrue(DungeonMobService.shouldBlockDungeonFriendlyFireForGameTest(victim, null, arrow),
                "A projectile owned by a Dungeon mob must not damage another Dungeon mob.");

        attacker.setTarget(victim);
        DungeonMobService.clearFriendlyDungeonTargetForGameTest(attacker);
        helper.assertTrue(attacker.getTarget() == null,
                "A managed Dungeon mob must drop a target that is another managed Dungeon mob.");
        attacker.setTarget(ordinaryMob);
        DungeonMobService.clearFriendlyDungeonTargetForGameTest(attacker);
        helper.assertTrue(attacker.getTarget() == ordinaryMob,
                "A managed Dungeon mob must retain valid non-Dungeon targets.");
        helper.succeed();
    }

    @GameTest
    public void karshaStacksExceedVanillaLimitAcrossInventoryAndContainerTransfers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack karsha = KarshaItem.createStack(192);
        helper.assertTrue(karsha.getCount() == 192 && karsha.getMaxStackSize() == KarshaItem.MAX_STACK_SIZE,
                "Karsha must support a 192-item stack with a 256-item maximum.");

        SimpleContainer chest = new SimpleContainer(1);
        Slot slot = new Slot(chest, 0, 0, 0);
        ItemStack remainder = slot.safeInsert(karsha.copy());
        helper.assertTrue(remainder.isEmpty() && chest.getItem(0).getCount() == 192
                        && slot.getMaxStackSize(chest.getItem(0)) == KarshaItem.MAX_STACK_SIZE,
                "Slot and Container transfer limits must both permit a Karsha stack above vanilla size.");

        ItemStack split = chest.removeItem(0, 64);
        helper.assertTrue(split.getCount() == 64 && chest.getItem(0).getCount() == 128,
                "Splitting a Karsha stack must preserve exact counts.");
        ItemStack leftover = chest.addItem(split);
        helper.assertTrue(leftover.isEmpty() && chest.getItem(0).getCount() == 192,
                "Merging a split Karsha stack back into a container must not lose or duplicate items.");

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getInventory().add(KarshaItem.createStack(192));
        int inventoryTotal = 0;
        int largestStack = 0;
        for (int slotIndex = 0; slotIndex < player.getInventory().getContainerSize(); slotIndex++) {
            ItemStack inventoryStack = player.getInventory().getItem(slotIndex);
            if (inventoryStack.getItem() instanceof KarshaItem) {
                inventoryTotal += inventoryStack.getCount();
                largestStack = Math.max(largestStack, inventoryStack.getCount());
            }
        }
        helper.assertTrue(inventoryTotal == 192 && largestStack == 192,
                "Player inventory pickup/add must preserve a single Karsha stack above 99.");

        var saved = ItemStack.CODEC.encodeStart(
                level.registryAccess().createSerializationContext(NbtOps.INSTANCE),
                KarshaItem.createStack(192)).getOrThrow();
        ItemStack restored = ItemStack.CODEC.parse(
                level.registryAccess().createSerializationContext(NbtOps.INSTANCE), saved).getOrThrow();
        helper.assertTrue(restored.getCount() == 192 && restored.getMaxStackSize() == KarshaItem.MAX_STACK_SIZE,
                "Karsha stack counts above vanilla limits must survive ItemStack serialization.");
        helper.succeed();
    }

    @GameTest
    public void dungeonContainerLootReplacesLegacyNbtLadderAndDoorItems(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        net.minecraft.world.SimpleContainer container = new net.minecraft.world.SimpleContainer(27);
        container.setItem(0, new ItemStack(Items.LADDER, 16));
        container.setItem(1, new ItemStack(Items.SPRUCE_DOOR, 4));
        int placed = DungeonGenerator.fillContainerForGameTest(level, container, BlockPos.ZERO,
                RandomSource.create(991L), 50, "RARE", 1.0D, 1.0D);
        boolean hasLegacyItems = container.getItems().stream().anyMatch(stack ->
                stack.is(Items.LADDER) || stack.is(Items.SPRUCE_DOOR));
        helper.assertTrue(placed > 0 && !hasLegacyItems,
                "Container population must clear obsolete NBT inventory entries before adding the approved loot pool.");
        helper.succeed();
    }

    @GameTest
    public void dungeonContainersGenerateDiverseRewardsAndFireballRespectsSafeImpactRules(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        boolean sawEquipment = false, sawFood = false, sawMisc = false, sawFireball = false;
        for (int seed = 0; seed < 256; seed++) {
            net.minecraft.world.SimpleContainer container = new net.minecraft.world.SimpleContainer(27);
            DungeonGenerator.fillContainerForGameTest(level, container, BlockPos.ZERO,
                    RandomSource.create(seed * 31L + 7L), 50, "RARE", 1.0D, 1.0D);
            for (ItemStack stack : container.getItems()) {
                if (stack.isEmpty()) continue;
                if (stack.getItem() instanceof FireballItem) sawFireball = true;
                else if (stack.is(Items.BREAD) || stack.is(Items.BAKED_POTATO) || stack.is(Items.COOKED_BEEF)
                        || stack.is(Items.COOKED_PORKCHOP) || stack.is(Items.GOLDEN_CARROT)
                        || stack.is(Items.APPLE) || stack.is(Items.COOKED_CHICKEN) || stack.is(Items.CARROT)) sawFood = true;
                else if (stack.is(Items.PAPER) || stack.is(Items.LEATHER) || stack.is(Items.STICK)
                        || stack.is(Items.STRING) || stack.is(Items.BONE) || stack.is(Items.ROTTEN_FLESH)
                        || stack.is(Items.SPIDER_EYE) || stack.is(Items.ARROW) || stack.is(Items.FEATHER)
                        || stack.is(Items.FLINT) || stack.is(Items.COAL) || stack.is(Items.GUNPOWDER)) sawMisc = true;
                else if (stack.is(Items.ENCHANTED_BOOK) || stack.is(KarshaItem.INSTANCE)) continue;
                else sawEquipment = true;
            }
        }
        helper.assertTrue(sawEquipment && sawFood && sawMisc && sawFireball,
                "Container loot must include equipment, food, miscellaneous supplies, and the special Fireball.");

        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        Mob ordinary = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.EVENT);
        Mob dungeon = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.EVENT);
        BlockPos center = helper.absolutePos(new BlockPos(6, 1, 6));
        ordinary.setPos(center.getX() + 0.5D, center.getY(), center.getZ() + 0.5D);
        dungeon.setPos(center.getX() + 0.8D, center.getY(), center.getZ() + 0.5D);
        DungeonMobService.markDungeonMobForGameTest(dungeon);
        level.addFreshEntity(ordinary);
        level.addFreshEntity(dungeon);
        level.setBlock(center.offset(1, 0, 0), Blocks.BRICKS.defaultBlockState(), 3);
        level.setBlock(center.offset(-1, 0, 0), Blocks.STONE.defaultBlockState(), 3);

        LargeFireball projectile = new LargeFireball(level, owner, new Vec3(0.0D, 0.0D, 1.0D), 0);
        projectile.setItem(FireballItem.createStack());
        projectile.setPos(center.getX() + 0.5D, center.getY() + 0.5D, center.getZ() + 0.5D);
        float ordinaryHealth = ordinary.getHealth();
        float dungeonHealth = dungeon.getHealth();
        FireballItem.detonateForGameTest(projectile, projectile.position());
        helper.assertTrue(ordinary.getHealth() < ordinaryHealth,
                "Fireball must damage ordinary hostile entities in its impact radius.");
        helper.assertTrue(dungeon.getHealth() == dungeonHealth,
                "Fireball must never damage managed Dungeon mobs.");
        helper.assertTrue(level.getBlockState(center.offset(1, 0, 0)).isAir()
                        && level.getBlockState(center.offset(-1, 0, 0)).is(Blocks.STONE),
                "Fireball may destroy explicitly whitelisted Brick blocks only; stone and Dungeon structure blocks remain intact.");
        // Do not leave live entities behind to consume shared ServerLevel RNG in later fixtures.
        ordinary.discard();
        dungeon.discard();
        owner.discard();
        projectile.discard();
        helper.succeed();
    }

    @GameTest
    public void allDungeonMobSpeciesSupportRandomMeleeAndRangedWeapons(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<EntityType<? extends Mob>> species = List.of(EntityTypes.ZOMBIE, EntityTypes.HUSK,
                EntityTypes.SKELETON, EntityTypes.STRAY, EntityTypes.BOGGED, EntityTypes.SPIDER,
                EntityTypes.CAVE_SPIDER, EntityTypes.WITHER_SKELETON);
        BlockPos origin = helper.absolutePos(new BlockPos(4, 2, 4));
        List<Mob> fixtures = new ArrayList<>();
        for (int i = 0; i < species.size(); i++) {
            Mob mob = species.get(i).create(level, EntitySpawnReason.EVENT);
            helper.assertTrue(mob != null, "Every approved Dungeon species must be constructible for weapon AI.");
            mob.setPos(origin.getX() + i * 2.0D, origin.getY(), origin.getZ());
            DungeonMobService.markDungeonMobForGameTest(mob);
            DungeonMobService.equipRangedWeaponForGameTest(mob, false);
            boolean vanillaBowAi = DungeonMobService.usesVanillaBowAIForGameTest(mob);
            helper.assertTrue(mob.getMainHandItem().is(Items.BOW)
                            && (vanillaBowAi ? !DungeonMobService.hasRangedGoalForGameTest(mob)
                            : DungeonMobService.hasRangedGoalForGameTest(mob)),
                    "Every Dungeon species must accept a Bow and use either vanilla Skeleton-family AI or the custom ranged AI.");
            DungeonMobService.equipRangedWeaponForGameTest(mob, true);
            helper.assertTrue(mob.getMainHandItem().is(Items.CROSSBOW)
                            && DungeonMobService.hasRangedGoalForGameTest(mob),
                    "Every Dungeon species must accept a Crossbow and retain one ranged AI goal.");
            fixtures.add(mob);
        }

        Mob sample = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.EVENT);
        boolean sawBow = false, sawCrossbow = false, sawMelee = false;
        RandomSource distributionRandom = RandomSource.create(0xA69L);
        int bowChoices = 0, crossbowChoices = 0, meleeChoices = 0;
        for (int roll = 0; roll < 4096; roll++) {
            net.minecraft.world.item.Item choice = DungeonMobService.chooseWeaponForGameTest(
                    sample, 3, "RARE", distributionRandom);
            if (choice == Items.BOW) { sawBow = true; bowChoices++; }
            else if (choice == Items.CROSSBOW) { sawCrossbow = true; crossbowChoices++; }
            else { sawMelee = true; meleeChoices++; }
        }
        helper.assertTrue(sawBow && sawCrossbow && sawMelee,
                "Weighted random loadouts must produce all three weapon classes; Bow=" + bowChoices
                        + ", Crossbow=" + crossbowChoices + ", melee=" + meleeChoices);

        Mob target = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.EVENT);
        target.setPos(origin.getX() + 12.0D, origin.getY(), origin.getZ());
        Mob bowShooter = fixtures.get(0);
        Mob crossbowShooter = fixtures.get(1);
        bowShooter.setPos(origin.getX(), origin.getY(), origin.getZ());
        crossbowShooter.setPos(origin.getX(), origin.getY(), origin.getZ() + 2.0D);
        bowShooter.setTarget(target);
        crossbowShooter.setTarget(target);
        DungeonMobService.equipRangedWeaponForGameTest(bowShooter, false);
        DungeonMobService.equipRangedWeaponForGameTest(crossbowShooter, true);

        AABB projectileBounds = new AABB(origin).inflate(24.0D);
        boolean bowFired = DungeonRangedAttackGoal.fireForGameTest(bowShooter, target);
        int bowProjectiles = level.getEntitiesOfClass(AbstractArrow.class, projectileBounds,
                arrow -> arrow.getOwner() == bowShooter).size();
        helper.assertTrue(bowFired && bowProjectiles > 0,
                "A non-Skeleton Dungeon mob must fire a real owned Arrow from its Bow.");

        boolean crossbowFired = DungeonRangedAttackGoal.fireForGameTest(crossbowShooter, target);
        int crossbowProjectiles = level.getEntitiesOfClass(AbstractArrow.class, projectileBounds,
                arrow -> arrow.getOwner() == crossbowShooter).size();
        helper.assertTrue(crossbowFired && crossbowProjectiles > 0
                        && !net.minecraft.world.item.CrossbowItem.isCharged(crossbowShooter.getMainHandItem()),
                "A non-Skeleton Dungeon mob must fire a real owned Arrow from its Crossbow and consume its charge.");
        helper.succeed();
    }

    @GameTest
    public void dungeonGearUsesCopperTierAndRandomCosmeticArmorTrims(GameTestHelper helper) {
        helper.assertTrue(DungeonMobService.armorForQualityIndexForGameTest(EquipmentSlot.HEAD, 1) == Items.COPPER_HELMET
                        && DungeonMobService.armorForQualityIndexForGameTest(EquipmentSlot.CHEST, 1) == Items.COPPER_CHESTPLATE
                        && DungeonMobService.armorForQualityIndexForGameTest(EquipmentSlot.LEGS, 1) == Items.COPPER_LEGGINGS
                        && DungeonMobService.armorForQualityIndexForGameTest(EquipmentSlot.FEET, 1) == Items.COPPER_BOOTS,
                "Copper armor must be a valid intermediate equipment quality tier.");
        helper.assertTrue(DungeonMobService.weaponForQualityIndexForGameTest(false, 1) == Items.COPPER_SWORD
                        && DungeonMobService.weaponForQualityIndexForGameTest(true, 1) == Items.COPPER_AXE,
                "Copper sword and axe must be present in the mob weapon quality pool.");

        ServerLevel level = helper.getLevel();
        ItemStack chest = new ItemStack(Items.COPPER_CHESTPLATE);
        var attributesBefore = chest.get(DataComponents.ATTRIBUTE_MODIFIERS);
        boolean trimmed = DungeonMobService.applyRandomArmorTrimForGameTest(level, chest, RandomSource.create(0xA68L));
        var trim = chest.get(DataComponents.TRIM);
        helper.assertTrue(trimmed && trim != null && trim.material().unwrapKey().isPresent()
                        && trim.pattern().unwrapKey().isPresent(),
                "Armor must receive a valid random vanilla registry trim.");
        var attributesAfter = chest.get(DataComponents.ATTRIBUTE_MODIFIERS);
        helper.assertTrue(java.util.Objects.equals(attributesBefore, attributesAfter),
                "Armor trims must remain cosmetic and must not change the item's attribute modifier component.");
        helper.succeed();
    }

    @GameTest
    public void dungeonMobTierLevelScaleStatsAndVanillaGear(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
        Mob mob = EntityTypes.ZOMBIE.spawn(level, pos, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(mob != null, "The vanilla test Zombie must spawn.");
        DungeonMobService.applyProgressionForGameTest(mob, 11, level.getRandom());
        helper.assertTrue(mob.getMaxHealth() > 20.0F
                        && mob.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() > 3.0D,
                "Higher Depth must scale hostile mob health and attack damage deterministically.");
        helper.assertTrue(mob.getItemBySlot(EquipmentSlot.HEAD) != null
                        && mob.entityTags().stream().anyMatch(tag -> tag.startsWith("arcanevault_unbound_level_band_"))
                        && mob.entityTags().stream().anyMatch(tag -> tag.startsWith("arcanevault_unbound_rarity_"))
                        && mob.entityTags().stream().anyMatch(tag -> tag.startsWith("arcanevault_unbound_level_")),
                "Tier and Level metadata plus vanilla equipment must be applied to Dungeon mobs.");
        helper.succeed();
    }

    @GameTest
    public void dungeonRarityWeightsAndTraitCountsFollowApprovedLevelBands(GameTestHelper helper) {
        helper.assertTrue(java.util.Arrays.equals(DungeonMobService.rarityWeightsForGameTest(1),
                        new int[]{7_000, 2_000, 700, 200, 80, 20})
                        && java.util.Arrays.equals(DungeonMobService.rarityWeightsForGameTest(10),
                        new int[]{5_200, 2_500, 1_200, 600, 300, 200})
                        && java.util.Arrays.equals(DungeonMobService.rarityWeightsForGameTest(20),
                        new int[]{4_400, 2_500, 1_400, 800, 500, 400})
                        && java.util.Arrays.equals(DungeonMobService.rarityWeightsForGameTest(30),
                        new int[]{3_600, 2_400, 1_600, 1_000, 700, 700})
                        && java.util.Arrays.equals(DungeonMobService.rarityWeightsForGameTest(40),
                        new int[]{3_000, 2_200, 1_700, 1_200, 900, 1_000})
                        && java.util.Arrays.equals(DungeonMobService.rarityWeightsForGameTest(50),
                        new int[]{2_500, 2_000, 1_800, 1_300, 1_100, 1_300}),
                "All six Level Bands must use their exact approved 10,000-point Rarity distribution.");
        helper.assertTrue(DungeonMobService.traitCountForGameTest("COMMON", 1, 4_999) == 0
                        && DungeonMobService.traitCountForGameTest("COMMON", 1, 5_000) == 1
                        && DungeonMobService.traitCountForGameTest("UNCOMMON", 1, 9_999) == 1
                        && DungeonMobService.traitCountForGameTest("RARE", 1, 5_999) == 1
                        && DungeonMobService.traitCountForGameTest("RARE", 1, 6_000) == 2
                        && DungeonMobService.traitCountForGameTest("EPIC", 1, 4_999) == 2
                        && DungeonMobService.traitCountForGameTest("EPIC", 1, 5_000) == 3
                        && DungeonMobService.traitCountForGameTest("LEGENDARY", 1, 4_999) == 3
                        && DungeonMobService.traitCountForGameTest("LEGENDARY", 1, 5_000) == 4
                        && DungeonMobService.traitCountForGameTest("MYTHIC", 50, 0) == 4
                        && DungeonMobService.traitCountForGameTest("MYTHIC", 51, 0) == 5
                        && DungeonMobService.traitCountForGameTest("MYTHIC", 101, 0) == 6,
                "Trait count must follow each approved Rarity distribution and Mythic Level formula.");
        helper.assertTrue(DungeonMobService.traitWeightForGameTest("SWIFT", 1) == 100
                        && DungeonMobService.traitWeightForGameTest("VENOMOUS", 1) == 10
                        && DungeonMobService.traitWeightForGameTest("UNSTOPPABLE", 1) == 2
                        && DungeonMobService.traitWeightForGameTest("VENOMOUS", 5) == 60
                        && DungeonMobService.traitWeightForGameTest("UNSTOPPABLE", 10) == 60
                        && DungeonMobService.traitWeightForGameTest("UNSTOPPABLE", 20) == 100,
                "Trait selection weights must progressively unlock the full Trait pool.");
        helper.assertTrue(DungeonMobService.enchantmentPowerForGameTest(2, "MYTHIC", false) == 24
                        && DungeonMobService.enchantmentPowerForGameTest(2, "MYTHIC", true) == 27,
                "Initial Enchantment Power must follow the reduced 8 + 3Q + 2R + 3 Brutal formula.");
        helper.assertTrue(DungeonGenerator.qualityIndexForLootScoreForGameTest(
                        DungeonMobService.lootScoreForGameTest(50, "MYTHIC")) == 5,
                "High Loot Scores must reach quality index five and permit Netherite container equipment.");
        helper.assertTrue(DungeonMobService.levelBandForGameTest(1) == 1
                        && DungeonMobService.levelBandForGameTest(9) == 1
                        && DungeonMobService.levelBandForGameTest(10) == 2
                        && DungeonMobService.levelBandForGameTest(49) == 5
                        && DungeonMobService.levelBandForGameTest(50) == 6
                        && DungeonMobService.levelBandForGameTest(60) == 7
                        && DungeonMobService.levelBandForGameTest(Integer.MAX_VALUE) > 6,
                "Level Bands must keep their approved boundaries and continue growing without a gameplay cap.");
        helper.assertTrue(java.util.Arrays.equals(DungeonMobService.rarityWeightsForGameTest(50),
                        DungeonMobService.rarityWeightsForGameTest(100_000))
                        && java.util.Arrays.equals(DungeonMobService.rarityWeightsForGameTest(Integer.MAX_VALUE),
                        DungeonMobService.rarityWeightsForGameTest(50)),
                "Levels beyond the final rarity band must use the stable endgame rarity distribution.");
        helper.succeed();
    }

    @GameTest
    public void dungeonMobPowerFormulaMatchesApprovedScalingAndStaysFinite(GameTestHelper helper) {
        double[] scaled = DungeonMobService.scaledAttributesForGameTest(20.0D, 3.0D, 2.0D,
                0.0D, 0.0D, 10, "RARE");
        double r = Math.pow(9.0D, 0.85D);
        double q = Math.pow(9.0D, 0.70D);
        helper.assertTrue(Math.abs(scaled[0] - 20.0D * (1.0D + 0.10D * r) * 1.23D) < 0.000001D
                        && Math.abs(scaled[1] - 3.0D * (1.0D + 0.045D * r) * 1.13D) < 0.000001D
                        && Math.abs(scaled[2] - (2.0D + 0.45D * q + 2.0D)) < 0.000001D
                        && Math.abs(scaled[3] - (0.12D * q + 0.5D)) < 0.000001D
                        && Math.abs(scaled[4] - (0.015D * q + 0.10D)) < 0.000001D,
                "Level and Rarity must combine with the exact approved Health, Damage, Armor, Toughness, and Knockback formulas.");
        double[] huge = DungeonMobService.scaledAttributesForGameTest(20.0D, 3.0D, 2.0D,
                0.0D, 0.0D, Integer.MAX_VALUE, "MYTHIC");
        helper.assertTrue(java.util.Arrays.stream(huge).allMatch(Double::isFinite)
                        && huge[0] <= 1_024.0D && huge[1] <= 1_024.0D
                        && huge[2] <= 1_024.0D && huge[3] <= 1_024.0D
                        && huge[4] <= 1.0D,
                "Extremely high Mob Levels must remain finite and inside safe attribute bounds.");
        helper.succeed();
    }

    @GameTest(maxTicks = 200)
    public void dungeonRoleEquipmentUsesRealShieldBlockingAndPreservesRangedAI(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        ServerPlayer attacker = helper.makeMockServerPlayerInLevel();
        Mob guardTarget = EntityTypes.SPIDER.spawn(level, pos.offset(0, 0, 1),
                net.minecraft.world.entity.EntitySpawnReason.EVENT);
        Mob zombie = EntityTypes.ZOMBIE.spawn(level, pos, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(zombie != null && guardTarget != null,
                "The resilient Zombie and hostile guard target must be available.");
        DungeonMobService.unmarkDungeonMobForGameTest(guardTarget);
        guardTarget.setNoAi(true);
        guardTarget.setPersistenceRequired();
        guardTarget.setNoGravity(true);
        guardTarget.setHealth(10000.0F);
        guardTarget.setPos(pos.getX() + 1.5D, pos.getY(), pos.getZ() + 0.5D);
        attacker.setPos(pos.getX() + 1.5D, pos.getY(), pos.getZ() + 0.5D);
        DungeonMobService.applyTraitForGameTest(zombie, "RESILIENT");
        DungeonMobService.equipRoleGearForGameTest(zombie, 3, "EPIC", level.getRandom());
        helper.assertTrue(zombie.getItemBySlot(EquipmentSlot.OFFHAND).is(Items.SHIELD)
                        && !zombie.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
                        && !zombie.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
                        && !zombie.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
                        && !zombie.getItemBySlot(EquipmentSlot.FEET).isEmpty(),
                "Resilient profiles must equip full armor and a real offhand Shield.");
        zombie.setTarget(guardTarget);
        zombie.lookAt(guardTarget, 30.0F, 30.0F);
        helper.assertTrue(zombie.getTarget() == guardTarget && guardTarget.isAlive()
                        && zombie.getItemInHand(net.minecraft.world.InteractionHand.OFF_HAND).is(Items.SHIELD)
                        && zombie.distanceToSqr(guardTarget) <= 25.0D,
                "Shield test preconditions must include a live hostile target and an accessible offhand Shield: "
                        + DungeonMobService.shieldGuardDiagnosticForGameTest(zombie));
        DungeonMobService.tickShieldGuardForGameTest(zombie);
        helper.assertTrue(zombie.isUsingItem() && zombie.getUseItem().is(Items.SHIELD),
                "The shield guard AI must begin using the offhand Shield when a target is in guard range: "
                        + DungeonMobService.shieldGuardDiagnosticForGameTest(zombie));

        helper.runAfterDelay(39, () -> {
            Mob activeGuardTarget = EntityTypes.SPIDER.spawn(level, pos.offset(0, 0, 1),
                    net.minecraft.world.entity.EntitySpawnReason.EVENT);
            helper.assertTrue(activeGuardTarget != null, "The active guard target must be present at the blocking check.");
            DungeonMobService.unmarkDungeonMobForGameTest(activeGuardTarget);
            activeGuardTarget.setNoAi(true);
            activeGuardTarget.setPersistenceRequired();
            activeGuardTarget.setNoGravity(true);
            activeGuardTarget.setHealth(10000.0F);
            activeGuardTarget.setPos(pos.getX() + 1.5D, pos.getY(), pos.getZ() + 0.5D);
            zombie.setTarget(activeGuardTarget);
            zombie.setNoAi(true);
            DungeonMobService.tickShieldGuardForGameTest(zombie);
            for (int i = 0; i < 6; i++) {
                ((com.usuup.arcanevault.mixin.LivingEntityTotemProtectionInvoker) (Object) zombie)
                        .arcanevault$invokeUpdatingUsingItem();
            }
            helper.assertTrue(zombie.isBlocking() && zombie.getUseItem().is(Items.SHIELD),
                    "The Shield must become an active block during its two-second guard window: "
                            + DungeonMobService.shieldGuardDiagnosticForGameTest(zombie));
            float healthBefore = zombie.getHealth();
            attacker.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            attacker.getAbilities().instabuild = false;
            attacker.getAbilities().invulnerable = false;
            attacker.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
            net.minecraft.world.damagesource.DamageSource axeDamageSource = level.damageSources().playerAttack(attacker);
            boolean damageAccepted = zombie.hurtServer(level, axeDamageSource, 5.0F);
            float healthAfterAxe = zombie.getHealth();
            helper.assertTrue(!damageAccepted && healthAfterAxe == healthBefore,
                    "A frontal axe hit must first be blocked by the active Shield: "
                            + DungeonMobService.shieldGuardDiagnosticForGameTest(zombie)
                            + ", damageAccepted=" + damageAccepted + ", health=" + healthBefore + "->" + healthAfterAxe
                            + ", attackerPos=" + attacker.position() + ", mobPos=" + zombie.position());
            net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.invoker()
                    .afterDamage(zombie, axeDamageSource, 5.0F, 0.0F, true);
            helper.assertTrue(!zombie.isUsingItem(),
                    "A blocked frontal axe hit must dispatch the Shield guard break callback.");
            DungeonMobService.tickShieldGuardForGameTest(zombie);
            helper.assertTrue(!zombie.isUsingItem(),
                    "An axe break must prevent the mob from immediately raising its Shield again.");
            zombie.setNoAi(false);

            // GameTest fixtures do not advance this mob's entity tick counter reliably;
            // advance it to the exact cooldown boundary before checking the resumed guard.
            zombie.tickCount = 240;
            zombie.setNoAi(true);
            zombie.setTarget(activeGuardTarget);
            zombie.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
            DungeonMobService.tickShieldGuardForGameTest(zombie);
            helper.assertTrue(zombie.isUsingItem() && zombie.getUseItem().is(Items.SHIELD),
                    "The Shield guard may resume after its axe-disable duration expires: "
                            + DungeonMobService.shieldGuardDiagnosticForGameTest(zombie));

                Mob skeleton = EntityTypes.SKELETON.spawn(level, pos.offset(3, 0, 0),
                        net.minecraft.world.entity.EntitySpawnReason.EVENT);
                helper.assertTrue(skeleton != null, "The ranged Skeleton fixture must spawn.");
                DungeonMobService.applyTraitForGameTest(skeleton, "BRUTAL");
                DungeonMobService.equipRoleGearForGameTest(skeleton, 3, "EPIC", level.getRandom());
                helper.assertTrue(skeleton.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.BOW),
                        "Skeleton-family mobs must keep their vanilla Bow attack path for Brutal ranged profiles.");

                Mob spider = EntityTypes.SPIDER.spawn(level, pos.offset(3, 0, 0),
                        net.minecraft.world.entity.EntitySpawnReason.EVENT);
                helper.assertTrue(spider != null, "The Spider fixture must spawn.");
                DungeonMobService.applyTraitForGameTest(spider, "RESILIENT");
                DungeonMobService.equipRoleGearForGameTest(spider, 3, "EPIC", level.getRandom());
                helper.assertTrue(!spider.getItemBySlot(EquipmentSlot.OFFHAND).is(Items.SHIELD),
                        "Spider-family profiles must not receive a Shield without an authored blocking profile.");
            helper.succeed();
        });
    }

    @GameTest
    public void dungeonBrutalRangedProfilesScaleBowDamageAndSpeciesRegeneration(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        Mob skeleton = EntityTypes.SKELETON.spawn(level, pos, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        Mob spider = EntityTypes.SPIDER.spawn(level, pos.offset(1, 0, 0), net.minecraft.world.entity.EntitySpawnReason.EVENT);
        Mob caveSpider = EntityTypes.CAVE_SPIDER.spawn(level, pos.offset(2, 0, 0), net.minecraft.world.entity.EntitySpawnReason.EVENT);
        Mob zombie = EntityTypes.ZOMBIE.spawn(level, pos.offset(6, 0, 0), net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(skeleton != null && spider != null && caveSpider != null && zombie != null,
                "All species-specific equipment and regeneration fixtures must spawn.");

        DungeonMobService.applyTraitForGameTest(skeleton, "BRUTAL");
        DungeonMobService.equipRoleGearForGameTest(skeleton, 4, "MYTHIC", level.getRandom());
        ItemStack bow = skeleton.getItemBySlot(EquipmentSlot.MAINHAND);
        var powerKey = ResourceKey.create(Registries.ENCHANTMENT,
                Identifier.fromNamespaceAndPath("minecraft", "power"));
        var power = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(powerKey).orElse(null);
        ItemEnchantments bowEnchantments = bow.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        helper.assertTrue(bow.is(Items.BOW) && power != null && bowEnchantments.getLevel(power) == 5,
                "Brutal ranged profiles must receive a high-impact Power V Bow because melee Attack Damage does not scale arrows.");

        helper.assertTrue(DungeonMobService.regenerationIntervalForGameTest(zombie) == 50
                        && DungeonMobService.regenerationHealAmountForGameTest(zombie) == 1.0F
                        && DungeonMobService.regenerationIntervalForGameTest(spider) == 45
                        && DungeonMobService.regenerationHealAmountForGameTest(spider) == 0.75F
                        && DungeonMobService.regenerationIntervalForGameTest(caveSpider) == 60
                        && DungeonMobService.regenerationHealAmountForGameTest(caveSpider) == 0.75F
                        && DungeonMobService.regenerationIntervalForGameTest(skeleton) == 60
                        && DungeonMobService.regenerationHealAmountForGameTest(skeleton) == 0.75F,
                "Regeneration must use species-aware rates: front-line undead, spiders, cave spiders, and ranged species are distinct.");

        Mob arrowOwner = EntityTypes.SKELETON.spawn(level, pos.offset(4, 0, 0),
                net.minecraft.world.entity.EntitySpawnReason.EVENT);
        var arrow = EntityTypes.ARROW.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(arrowOwner != null && arrow != null, "Projectile ownership fixtures must spawn.");
        arrow.setOwner(arrowOwner);
        helper.assertTrue(DungeonMobService.resolveDungeonAttackerForGameTest(null, arrow) == arrowOwner,
                "Projectile damage must resolve the owning Mob so Venomous ranged profiles can apply their authored debuff.");
        helper.succeed();
    }

    @GameTest
    public void dungeonSkeletonFamilyUsesVanillaBowProjectileAttackPath(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
        Mob target = EntityTypes.IRON_GOLEM.spawn(level, pos.offset(0, 0, 8),
                net.minecraft.world.entity.EntitySpawnReason.EVENT);
        Mob skeleton = EntityTypes.SKELETON.spawn(level, pos, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(skeleton != null && target != null,
                "The Dungeon Skeleton and ranged Iron Golem target fixtures must spawn.");
        DungeonMobService.applyProgressionForGameTest(skeleton, 10, RandomSource.create(1001L));
        DungeonMobService.markDungeonMobForGameTest(skeleton);
        DungeonMobService.equipRangedWeaponForGameTest(skeleton, false);
        helper.assertTrue(skeleton instanceof net.minecraft.world.entity.monster.RangedAttackMob
                        && skeleton.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.BOW),
                "Dungeon Skeleton-family profiles must retain a Bow and vanilla RangedAttackMob behavior.");
        ((net.minecraft.world.entity.monster.RangedAttackMob) skeleton).performRangedAttack(target, 1.0F);
        boolean firedArrow = false;
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow arrow
                    && arrow.getOwner() == skeleton) {
                firedArrow = true;
                break;
            }
        }
        helper.assertTrue(firedArrow,
                "The vanilla Skeleton ranged-attack callback must create an Arrow owned by the Dungeon Skeleton.");
        helper.succeed();
    }

    @GameTest
    public void dungeonVenomousRangedProfilesApplyEffectsThroughProjectileOwner(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        Mob skeleton = EntityTypes.SKELETON.spawn(level, pos, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        ServerPlayer victim = helper.makeMockServerPlayerInLevel();
        var arrow = EntityTypes.ARROW.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(skeleton != null && victim != null && arrow != null,
                "Venomous projectile and player-victim fixtures must spawn.");
        skeleton.setPersistenceRequired();
        DungeonMobService.markDungeonMobForGameTest(skeleton);
        DungeonMobService.applyTraitForGameTest(skeleton, "VENOMOUS");
        arrow.setOwner(skeleton);

        DungeonMobService.applyVenomousDamageForGameTest(victim, null, arrow, 2.0F, false);
        helper.assertTrue(victim.hasEffect(MobEffects.POISON),
                "A projectile's Dungeon Mob owner must apply the Venomous effect to its victim.");
        victim.removeEffect(MobEffects.POISON);
        DungeonMobService.applyVenomousDamageForGameTest(victim, null, arrow, 2.0F, true);
        helper.assertTrue(!victim.hasEffect(MobEffects.POISON),
                "Blocked projectile damage must not apply a Venomous effect.");
        DungeonMobService.applyVenomousDamageForGameTest(victim, null, arrow, 0.0F, false);
        helper.assertTrue(!victim.hasEffect(MobEffects.POISON),
                "Zero-damage projectile events must not apply a Venomous effect.");

        Mob stray = EntityTypes.STRAY.spawn(level, pos.offset(4, 0, 0),
                net.minecraft.world.entity.EntitySpawnReason.EVENT);
        Mob wither = EntityTypes.WITHER_SKELETON.spawn(level, pos.offset(6, 0, 0),
                net.minecraft.world.entity.EntitySpawnReason.EVENT);
        Mob caveSpider = EntityTypes.CAVE_SPIDER.spawn(level, pos.offset(8, 0, 0),
                net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(stray != null && wither != null && caveSpider != null,
                "Species-specific Venomous fixtures must spawn.");
        for (Mob mob : List.of(stray, wither, caveSpider)) {
            DungeonMobService.markDungeonMobForGameTest(mob);
            DungeonMobService.applyTraitForGameTest(mob, "VENOMOUS");
        }
        DungeonMobService.applyVenomousDamageForGameTest(victim, stray, null, 1.0F, false);
        helper.assertTrue(victim.hasEffect(MobEffects.SLOWNESS),
                "Stray Venomous attacks must apply their Frost-themed Slowness effect.");
        victim.removeEffect(MobEffects.SLOWNESS);
        DungeonMobService.applyVenomousDamageForGameTest(victim, wither, null, 1.0F, false);
        helper.assertTrue(victim.hasEffect(MobEffects.WITHER),
                "Wither Skeleton Venomous attacks must apply Wither.");
        victim.removeEffect(MobEffects.WITHER);
        DungeonMobService.applyVenomousDamageForGameTest(victim, caveSpider, null, 1.0F, false);
        helper.assertTrue(victim.hasEffect(MobEffects.POISON)
                        && victim.getEffect(MobEffects.POISON).getDuration() == 160,
                "Cave Spider Venomous attacks must apply the longer Poison profile.");
        helper.succeed();
    }

    @GameTest
    public void dungeonQuestGatedEnchantmentsAreExcludedFromMobEquipment(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(DungeonMobService.isQuestGatedEnchantmentForGameTest(level, "arcanevault", "oathstrike")
                        && DungeonMobService.isQuestGatedEnchantmentForGameTest(level, "arcanevault", "oathvolley"),
                "Oathstrike and Oathvolley must be registered in the explicit quest-gated enchantment tag.");
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        Mob zombie = EntityTypes.ZOMBIE.spawn(level, pos, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(zombie != null, "The equipment enchantment fixture must spawn.");
        DungeonMobService.applyTraitForGameTest(zombie, "BRUTAL");
        DungeonMobService.equipRoleGearForGameTest(zombie, 4, "MYTHIC", level.getRandom());
        helper.assertTrue(!DungeonMobService.equipmentHasQuestGatedEnchantForGameTest(zombie),
                "No equipped item may receive a quest-gated enchantment.");
        helper.succeed();
    }

    @GameTest
    public void dungeonTraitCombinationIdentityUsesEveryAssignedTrait(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        Mob zombie = EntityTypes.ZOMBIE.spawn(level, pos, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        Mob spider = EntityTypes.SPIDER.spawn(level, pos.offset(2, 0, 0), net.minecraft.world.entity.EntitySpawnReason.EVENT);
        Mob caveSpider = EntityTypes.CAVE_SPIDER.spawn(level, pos.offset(4, 0, 0), net.minecraft.world.entity.EntitySpawnReason.EVENT);
        Mob witherSkeleton = EntityTypes.WITHER_SKELETON.spawn(level, pos.offset(6, 0, 0), net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(zombie != null && spider != null && caveSpider != null && witherSkeleton != null,
                "All species identity fixtures must spawn.");
        DungeonMobService.applyTraitForGameTest(zombie, "SWIFT");
        DungeonMobService.applyTraitForGameTest(zombie, "BRUTAL");
        DungeonMobService.applyTraitForGameTest(zombie, "VENOMOUS");
        DungeonMobService.applyTraitForGameTest(spider, "VENOMOUS");
        DungeonMobService.applyTraitForGameTest(caveSpider, "VENOMOUS");
        DungeonMobService.applyTraitForGameTest(witherSkeleton, "UNSTOPPABLE");
        helper.assertTrue(DungeonMobService.variantNameForGameTest(zombie)
                        .equals("Riftstalker + Oathbreaker + Blightbound")
                        && DungeonMobService.variantNameForGameTest(spider).equals("Venomspitter")
                        && DungeonMobService.variantNameForGameTest(caveSpider).equals("Toximancer")
                        && DungeonMobService.variantNameForGameTest(witherSkeleton).equals("Unbound Executioner"),
                "Identity must include the complete ordered Trait set and use each species' approved names.");
        helper.succeed();
    }

    @GameTest
    public void dungeonMobDeathLootAddsMaterialAndIndependentKarsha(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        Mob mob = EntityTypes.ZOMBIE.spawn(level, pos, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(mob != null, "The vanilla test Zombie must spawn.");
        mob.addTag("arcanevault_unbound_dungeon_mob");
        mob.addTag("arcanevault_unbound_level_band_4");
        mob.addTag("arcanevault_unbound_level_20");
        mob.addTag("arcanevault_unbound_rarity_mythic");
        List<ItemStack> vanillaDrops = new ArrayList<>(List.of(
                new ItemStack(Items.ROTTEN_FLESH), new ItemStack(Items.BONE), new ItemStack(Items.ARROW)));
        DungeonMobService.clearVanillaLootForGameTest(mob, vanillaDrops);
        helper.assertTrue(vanillaDrops.isEmpty()
                        && DungeonMobService.shouldReplaceVanillaLootForGameTest(mob),
                "Dungeon mobs must suppress their entire vanilla loot table before custom material drops are added.");
        DungeonMobService.dropUpgradeMaterialForGameTest(level, mob);
        DungeonMobService.dropKarshaForGameTest(level, mob, 0.0D);
        var drops = level.getEntities((Entity) null, new AABB(pos.getX() - 2, pos.getY() - 1, pos.getZ() - 2,
                pos.getX() + 3, pos.getY() + 3, pos.getZ() + 3), entity -> entity instanceof ItemEntity);
        boolean hasMaterial = drops.stream().filter(ItemEntity.class::isInstance).map(ItemEntity.class::cast)
                .anyMatch(item -> item.getItem().is(Items.COAL) || item.getItem().is(Items.COPPER_INGOT)
                        || item.getItem().is(Items.IRON_INGOT) || item.getItem().is(Items.GOLD_INGOT)
                        || item.getItem().is(Items.DIAMOND) || item.getItem().is(Items.NETHERITE_INGOT));
        int karshaCount = drops.stream().filter(ItemEntity.class::isInstance).map(ItemEntity.class::cast)
                .filter(item -> item.getItem().is(KarshaItem.INSTANCE))
                .mapToInt(item -> item.getItem().getCount()).sum();
        helper.assertTrue(drops.size() == 2 && hasMaterial
                        && karshaCount == DungeonMobService.karshaQuantityForGameTest(20, "MYTHIC"),
                "A valid Dungeon kill must roll material and Karsha as independent physical item rewards.");
        helper.assertTrue(DungeonMobService.netheriteDropChanceBasisForGameTest(100_000, "MYTHIC") == 100,
                "Netherite material chance must scale through Loot Score and never exceed one percent.");

        Mob highLevel = EntityTypes.ZOMBIE.spawn(level, pos.offset(6, 0, 0),
                net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(highLevel != null, "The high-Level Karsha split fixture must spawn.");
        highLevel.addTag("arcanevault_unbound_level_100000");
        highLevel.addTag("arcanevault_unbound_rarity_mythic");
        DungeonMobService.dropKarshaForGameTest(level, highLevel, 0.0D);
        var splitDrops = level.getEntities((Entity) null,
                new AABB(pos.getX() + 4, pos.getY() - 1, pos.getZ() - 2,
                        pos.getX() + 10, pos.getY() + 3, pos.getZ() + 2),
                entity -> entity instanceof ItemEntity item && item.getItem().is(KarshaItem.INSTANCE));
        int splitTotal = splitDrops.stream().filter(ItemEntity.class::isInstance).map(ItemEntity.class::cast)
                .mapToInt(item -> item.getItem().getCount()).sum();
        boolean legalStacks = splitDrops.stream().filter(ItemEntity.class::isInstance).map(ItemEntity.class::cast)
                .allMatch(item -> item.getItem().getCount() <= 64);
        int expectedSplitTotal = DungeonMobService.karshaQuantityForGameTest(100_000, "MYTHIC");
        helper.assertTrue(splitTotal == expectedSplitTotal && legalStacks
                        && splitDrops.size() == (expectedSplitTotal + 63) / 64,
                "High-Level Karsha drops must split into complete legal stacks of at most 64.");
        helper.succeed();
    }

    @GameTest
    public void dungeonMobExperienceFormulaMatchesApprovedScaling(GameTestHelper helper) {
        helper.assertTrue(DungeonMobService.lootScoreForGameTest(1, "COMMON") == 0.0D
                        && Math.abs(DungeonMobService.lootScoreForGameTest(1, "MYTHIC") - 0.60D) < 1.0E-9D,
                "Loot Score must begin at 0 for Level 1 Common and 0.60 for Level 1 Mythic.");
        int[] weights = DungeonMobService.materialDropWeightsForGameTest(50, "MYTHIC");
        int weightTotal = weights[0] + weights[1] + weights[2] + weights[3];
        helper.assertTrue(weightTotal <= 10_000 && weightTotal > 0,
                "Material weights must remain normalized with Coal as the remaining probability.");
        helper.assertTrue(Math.abs(DungeonMobService.karshaDropChanceForGameTest(1, "COMMON") - 0.05D) < 1.0E-9D
                        && DungeonMobService.karshaDropChanceForGameTest(100_000, "MYTHIC") == 0.60D,
                "Karsha chance must use its Level/Rarity formula and the 60% cap.");
        helper.assertTrue(DungeonMobService.karshaQuantityForGameTest(61, "MYTHIC") == 6,
                "Karsha quantity must include Level bands and the Mythic quantity bonus.");
        helper.assertTrue(DungeonMobService.experienceDropForGameTest(5, 1, "COMMON") == 25
                        && DungeonMobService.experienceDropForGameTest(0, 51, "MYTHIC") == 0
                        && DungeonMobService.experienceDropForGameTest(Integer.MAX_VALUE, Integer.MAX_VALUE, "MYTHIC")
                        == Integer.MAX_VALUE,
                "XP must use the 5x Level 1 Common baseline, preserve zero-XP vanilla mobs, and clamp safely.");

        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        Mob dungeon = EntityTypes.SKELETON.spawn(level, pos, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(dungeon != null, "The XP mixin fixture must spawn.");
        dungeon.addTag("arcanevault_unbound_dungeon_mob");
        dungeon.addTag("arcanevault_unbound_level_1");
        dungeon.addTag("arcanevault_unbound_rarity_common");
        DungeonMobService.beginBaseExperienceCaptureForGameTest();
        int dungeonBaseXp = DungeonMobService.baseExperienceForGameTest(dungeon, level);
        int vanillaBaseXp = DungeonMobService.endBaseExperienceCaptureForGameTest();
        int expectedDungeonBaseXp = DungeonMobService.experienceDropForGameTest(vanillaBaseXp, 1, "COMMON");
        helper.assertTrue(vanillaBaseXp > 0 && dungeonBaseXp == expectedDungeonBaseXp,
                "The Mob base-XP mixin must scale the raw vanilla value from the exact same method call. "
                        + "vanillaBase=" + vanillaBaseXp + ", dungeonBase=" + dungeonBaseXp
                        + ", expected=" + expectedDungeonBaseXp
                        + ", dungeonTagged=" + DungeonMobService.isDungeonMobForExperienceMixin(dungeon));
        helper.succeed();
    }

    @GameTest
    public void dungeonEliteTraitsApplyTheirSixApprovedEffects(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(2, 2, 2));
        Mob swift = EntityTypes.ZOMBIE.spawn(level, base, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        Mob brutal = EntityTypes.ZOMBIE.spawn(level, base.offset(2, 0, 0), net.minecraft.world.entity.EntitySpawnReason.EVENT);
        Mob resilient = EntityTypes.ZOMBIE.spawn(level, base.offset(4, 0, 0), net.minecraft.world.entity.EntitySpawnReason.EVENT);
        Mob venomous = EntityTypes.ZOMBIE.spawn(level, base.offset(6, 0, 0), net.minecraft.world.entity.EntitySpawnReason.EVENT);
        Mob regeneration = EntityTypes.ZOMBIE.spawn(level, base.offset(8, 0, 0), net.minecraft.world.entity.EntitySpawnReason.EVENT);
        Mob unstoppable = EntityTypes.ZOMBIE.spawn(level, base.offset(10, 0, 0), net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(swift != null && brutal != null && resilient != null && venomous != null
                        && regeneration != null && unstoppable != null,
                "All six trait fixtures must spawn.");
        double baseSpeed = swift.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue();
        double baseAttack = brutal.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue();
        DungeonMobService.applyTraitForGameTest(swift, "SWIFT");
        DungeonMobService.applyTraitForGameTest(brutal, "BRUTAL");
        DungeonMobService.applyTraitForGameTest(resilient, "RESILIENT");
        DungeonMobService.applyTraitForGameTest(venomous, "VENOMOUS");
        DungeonMobService.applyTraitForGameTest(regeneration, "REGENERATION");
        DungeonMobService.applyTraitForGameTest(unstoppable, "UNSTOPPABLE");
        helper.assertTrue(swift.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue() > baseSpeed,
                "Swift must increase movement speed.");
        helper.assertTrue(brutal.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() > baseAttack,
                "Brutal must increase attack damage.");
        helper.assertTrue(resilient.getAttribute(Attributes.ARMOR).getBaseValue() >= 4.0D,
                "Resilient must add armor.");
        helper.assertTrue(DungeonMobService.isVenomousForGameTest(venomous),
                "Venomous must persist its trait tag.");
        helper.assertTrue(DungeonMobService.traitLabelsForGameTest(venomous).equals("Venomous"),
                "Venomous must appear in the trait tooltip.");
        regeneration.setHealth(Math.max(1.0F, regeneration.getMaxHealth() - 2.0F));
        float regenerationHealthBefore = regeneration.getHealth();
        DungeonMobService.tickRegenerationForGameTest(regeneration);
        helper.assertTrue(regeneration.getHealth() > regenerationHealthBefore,
                "Regeneration must periodically restore health even on undead species.");
        helper.assertTrue(unstoppable.getAttribute(Attributes.KNOCKBACK_RESISTANCE).getBaseValue() >= 0.75D,
                "Unstoppable must increase knockback resistance.");
        helper.succeed();
    }

    @GameTest
    public void dungeonResetBarrierEnclosesTheFullThreeByThreeSpawnCore(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int radius = DungeonResetService.barrierRadiusForGameTest();
        for (int y = 64; y <= 66; y++) for (int offset = -radius; offset <= radius; offset++) {
            for (BlockPos pos : List.of(new BlockPos(offset, y, -radius), new BlockPos(offset, y, radius),
                    new BlockPos(-radius, y, offset), new BlockPos(radius, y, offset))) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
        }
        List<BlockPos> barrier = DungeonResetService.placeBarrierBoundaryForGameTest(level);
        helper.assertTrue(radius == 14 && barrier.size() == 336
                        && level.getBlockState(new BlockPos(14, 64, 0)).is(Blocks.BARRIER)
                        && level.getBlockState(new BlockPos(-14, 66, 14)).is(Blocks.BARRIER),
                "The temporary barrier must surround the complete 3x3 spawn core with a one-block margin.");
        DungeonResetService.removeBarrierBoundaryForGameTest(level, barrier);
        helper.assertTrue(level.getBlockState(new BlockPos(14, 64, 0)).isAir(),
                "The enlarged temporary barrier must still be removed after reset.");
        helper.succeed();
    }

    @GameTest
    public void dungeonRoomSanitizerRemovesStrayDoorAndInvalidLanternDropsOnly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos supportedLantern = origin.above();
        BlockPos unsupportedLantern = origin.offset(2, 1, 0);
        BlockPos strayDoor = origin.offset(1, 1, 0);
        level.setBlock(origin, Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState(), 3);
        level.setBlock(supportedLantern, Blocks.SOUL_LANTERN.defaultBlockState(), 2);
        level.setBlock(unsupportedLantern, Blocks.SOUL_LANTERN.defaultBlockState(), 2);
        level.setBlock(strayDoor, Blocks.SPRUCE_DOOR.defaultBlockState(), 2);
        ItemEntity lanternDrop = new ItemEntity(level, origin.getX() + 0.5D, origin.getY() + 1.2D,
                origin.getZ() + 0.5D, new ItemStack(Items.SOUL_LANTERN));
        ItemEntity doorDrop = new ItemEntity(level, origin.getX() + 1.5D, origin.getY() + 1.2D,
                origin.getZ() + 0.5D, new ItemStack(Items.SPRUCE_DOOR));
        level.addFreshEntity(lanternDrop);
        level.addFreshEntity(doorDrop);

        DungeonGenerator.sanitizeRoomFootprintForGameTest(level, origin, 3, 3, 3);
        helper.assertTrue(level.getBlockState(strayDoor).isAir(),
                "Unexpected Spruce Door blocks must be removed from generated room footprints.");
        helper.assertTrue(level.getBlockState(supportedLantern).is(Blocks.SOUL_LANTERN),
                "Supported authored Soul Lanterns must be preserved.");
        helper.assertTrue(level.getBlockState(unsupportedLantern).isAir(),
                "Unsupported Soul Lantern blocks must be removed without changing valid lantern layout.");
        helper.assertTrue(!lanternDrop.isAlive() && !doorDrop.isAlive(),
                "Stray Soul Lantern and Spruce Door item drops must not remain scattered in the room.");
        helper.succeed();
    }

    @GameTest
    public void dungeonNameplateLineOfSightUsesRangeAndOcclusion(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer viewer = helper.makeMockServerPlayerInLevel();
        BlockPos viewerPos = helper.absolutePos(new BlockPos(1, 2, 1));
        viewer.setPos(viewerPos.getX() + 0.5D, viewerPos.getY(), viewerPos.getZ() + 0.5D);
        BlockPos mobPos = viewerPos.offset(4, 0, 0);
        Mob mob = EntityTypes.ZOMBIE.spawn(level, mobPos, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(mob != null, "The nameplate test mob must spawn.");
        mob.setPos(mobPos.getX() + 0.5D, mobPos.getY(), mobPos.getZ() + 0.5D);
        helper.assertTrue(DungeonMobService.canViewerSeeNameplateForGameTest(viewer, mob),
                "A nearby mob with unobstructed line of sight must show its nameplate.");
        level.setBlock(viewerPos.offset(2, 1, 0), Blocks.STONE.defaultBlockState(), 3);
        helper.assertTrue(!DungeonMobService.canViewerSeeNameplateForGameTest(viewer, mob),
                "An opaque wall between viewer and mob must hide the nameplate.");
        helper.succeed();
    }

    @GameTest
    public void dungeonSpawnAndDeathEffectsUseRegisteredArcaneVaultAudio(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        Mob mob = EntityTypes.ZOMBIE.spawn(level, pos, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(mob != null && DungeonEffects.soundEventsRegisteredForGameTest(),
                "Both original ArcaneVault Dungeon sound events must be registered.");
        DungeonMobService.spawnEffectForGameTest(level, mob);
        DungeonMobService.deathEffectForGameTest(level, mob);
        helper.succeed();
    }

    private static void prepareRelocationRoom(ServerLevel level, int cellX, int cellZ) {
        int anchorX = Math.floorDiv(cellX, 2) * 2;
        int anchorZ = Math.floorDiv(cellZ, 2) * 2;
        loadGroupChunks(level, anchorX, anchorZ);
        DungeonSavedData.get(level).stampCell(cellX, cellZ, DungeonGenerator.ROOM_HEIGHT);
        BlockPos origin = DungeonGenerator.GRID_ORIGIN.offset(
                cellX * DungeonGenerator.CELL_SIZE - 4, 0,
                cellZ * DungeonGenerator.CELL_SIZE - 4);
        for (int dx = 0; dx < DungeonGenerator.CELL_SIZE; dx++) {
            for (int dz = 0; dz < DungeonGenerator.CELL_SIZE; dz++) {
                level.setBlock(origin.offset(dx, 0, dz), Blocks.STONE.defaultBlockState(), 3);
                for (int y = 1; y <= DungeonGenerator.ROOM_HEIGHT; y++) {
                    level.setBlock(origin.offset(dx, y, dz), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
    }

    private static void loadGroupChunks(ServerLevel level, int anchorX, int anchorZ) {
        BlockPos origin = DungeonGenerator.GRID_ORIGIN.offset(anchorX * 9 - 4, 0, anchorZ * 9 - 4);
        int maxX = origin.getX() + 17;
        int maxZ = origin.getZ() + 17;
        for (int cx = Math.floorDiv(origin.getX(), 16); cx <= Math.floorDiv(maxX, 16); cx++)
            for (int cz = Math.floorDiv(origin.getZ(), 16); cz <= Math.floorDiv(maxZ, 16); cz++) level.getChunk(cx, cz);
    }

    private static void runBuilderWithoutDoorPhase(GameTestHelper helper,
            DungeonGenerator.GroupBuilder builder, Runnable completed) {
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(!builder.phaseName().equals("DOORS"),
                    "The UnboundDungeon generator must never carve automatic door openings.");
            boolean done = builder.step();
            if (done) completed.run();
            else if (builder.isAborted()) helper.fail("Dungeon group builder aborted before finalization.");
            else runBuilderWithoutDoorPhase(helper, builder, completed);
        });
    }

    private static void runBuilder(GameTestHelper helper, DungeonGenerator.GroupBuilder builder, Runnable completed) {
        helper.runAfterDelay(1, () -> {
            boolean done = builder.step();
            if (done) completed.run();
            else if (builder.isAborted()) helper.fail("Dungeon group builder aborted before finalization.");
            else runBuilder(helper, builder, completed);
        });
    }

    @GameTest
    public void dungeonArmorKeepsVanillaEffectivenessAtEveryDepth(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
        int[] audit = DungeonEquipmentService.auditForGameTest(player, 1);
        helper.assertTrue(DungeonEquipmentService.incomingDamageMultiplierForGameTest(player) == 1.0D
                        && audit[1] == 0 && audit[2] == 0,
                "Netherite armor must not be counted as over-limit gear or defensive enchantment.");
        helper.succeed();
    }

}