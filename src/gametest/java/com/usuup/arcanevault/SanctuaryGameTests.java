package com.usuup.arcanevault;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.levelgen.structure.placement.DimensionOriginStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

import java.io.IOException;
import java.io.Reader;
import java.util.List;

public final class SanctuaryGameTests implements CustomTestMethodInvoker {
    private static final Identifier SANCTUARY_ID =
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "sanctuary");
    private static final ResourceKey<Structure> SANCTUARY_KEY =
            ResourceKey.create(Registries.STRUCTURE, SANCTUARY_ID);
    private static final ResourceKey<Structure> SPAWN_EXCLUSION_KEY =
            ResourceKey.create(Registries.STRUCTURE,
                    Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "spawn_exclusion_anchor"));
    private static final ResourceKey<StructureSet> SANCTUARY_SET_KEY =
            ResourceKey.create(Registries.STRUCTURE_SET, SANCTUARY_ID);
    private static final ResourceKey<StructureSet> SPAWN_EXCLUSION_SET_KEY =
            ResourceKey.create(Registries.STRUCTURE_SET,
                    Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "spawn_exclusion"));
    private static final ResourceKey<StructureTemplatePool> SANCTUARY_POOL_KEY =
            ResourceKey.create(Registries.TEMPLATE_POOL, SANCTUARY_ID);
    private static final TagKey<Biome> SANCTUARY_BIOME_TAG =
            TagKey.create(Registries.BIOME,
                    Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "has_structure/sanctuary"));
    private static final TagKey<Biome> SPAWN_EXCLUSION_BIOME_TAG =
            TagKey.create(Registries.BIOME,
                    Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "spawn_exclusion_anchor"));

    @GameTest
    public void sanctuaryWorldgenRegistriesAndVanillaLocateAreAvailable(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var structureRegistry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        var structureHolder = structureRegistry.get(SANCTUARY_KEY);
        helper.assertTrue(structureHolder.isPresent(), "arcanevault:sanctuary structure registry entry is missing");
        helper.assertTrue(structureRegistry.get(SPAWN_EXCLUSION_KEY).isPresent(),
                "arcanevault:spawn_exclusion_anchor structure registry entry is missing");

        var structureSetRegistry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET);
        helper.assertTrue(structureSetRegistry.get(SANCTUARY_SET_KEY).isPresent(),
                "arcanevault:sanctuary structure_set registry entry is missing");
        helper.assertTrue(structureSetRegistry.get(SPAWN_EXCLUSION_SET_KEY).isPresent(),
                "arcanevault:spawn_exclusion structure_set registry entry is missing");

        var templatePoolRegistry = level.registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
        helper.assertTrue(templatePoolRegistry.get(SANCTUARY_POOL_KEY).isPresent(),
                "arcanevault:sanctuary template_pool registry entry is missing");

        var biomeRegistry = level.registryAccess().lookupOrThrow(Registries.BIOME);
        helper.assertTrue(biomeRegistry.getTagOrEmpty(SANCTUARY_BIOME_TAG).iterator().hasNext(),
                "arcanevault:has_structure/sanctuary biome tag is missing or empty");
        helper.assertTrue(biomeRegistry.getTagOrEmpty(SPAWN_EXCLUSION_BIOME_TAG).iterator().hasNext(),
                "Spawn-exclusion biome tag must be non-empty so vanilla includes its concentric-ring set");
        var spawnAnchorStructure = structureRegistry.get(SPAWN_EXCLUSION_KEY).orElseThrow().value();
        helper.assertTrue(spawnAnchorStructure.biomes().iterator().hasNext(),
                "Spawn-exclusion anchor must be biome-eligible even though its empty pool places no blocks");

        Holder<Structure> holder = structureHolder.orElseThrow();
        level.findNearestMapStructure(HolderSet.direct(holder),
                helper.absolutePos(new BlockPos(0, 1, 0)), 128, false);
        helper.succeed();
    }

    @GameTest
    public void sanctuaryWorldgenJsonUsesSurfaceMinusOneAndRigidTemplate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        JsonObject structure = readJson(level, "worldgen/structure/sanctuary.json");
        helper.assertTrue(structure.getAsJsonObject("start_height").get("absolute").getAsInt() == -1,
                "Sanctuary start_height must be exactly one block below WORLD_SURFACE_WG");
        helper.assertTrue("WORLD_SURFACE_WG".equals(structure.get("project_start_to_heightmap").getAsString()),
                "Sanctuary must project its start to WORLD_SURFACE_WG");

        JsonObject pool = readJson(level, "worldgen/template_pool/sanctuary.json");
        JsonObject element = pool.getAsJsonArray("elements").get(0).getAsJsonObject()
                .getAsJsonObject("element");
        helper.assertTrue("minecraft:single_pool_element".equals(element.get("element_type").getAsString()),
                "Sanctuary template pool must use a single vanilla pool element");
        helper.assertTrue("arcanevault:sanctuary".equals(element.get("location").getAsString()),
                "Sanctuary template pool must reference the existing sanctuary.nbt template");
        helper.assertTrue("rigid".equals(element.get("projection").getAsString()),
                "Sanctuary template pool projection must remain rigid");
        helper.succeed();
    }

    @GameTest
    public void sanctuarySpawnExclusionKeepsWorldSpawnClearByOneThousandBlocks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        JsonObject sanctuarySet = readJson(level, "worldgen/structure_set/sanctuary.json");
        JsonObject placement = sanctuarySet.getAsJsonObject("placement");
        helper.assertTrue("minecraft:random_spread".equals(placement.get("type").getAsString()),
                "Sanctuary must use vanilla random_spread placement");
        JsonObject exclusion = placement.getAsJsonObject("exclusion_zone");
        helper.assertTrue("arcanevault:spawn_exclusion".equals(exclusion.get("other_set").getAsString()),
                "Sanctuary must use the world-spawn exclusion structure set");
        helper.assertTrue(exclusion.get("chunk_count").getAsInt() == 16,
                "Spawn exclusion zone must use the maximum vanilla exclusion radius");

        JsonObject spawnSet = readJson(level, "worldgen/structure_set/spawn_exclusion.json");
        JsonObject spawnPlacement = spawnSet.getAsJsonObject("placement");
        helper.assertTrue("minecraft:dimension_origin".equals(spawnPlacement.get("type").getAsString()),
                "Spawn exclusion marker set must use a vanilla dimension_origin placement");
        JsonObject spawnAnchor = readJson(level, "worldgen/structure/spawn_exclusion_anchor.json");
        helper.assertTrue("minecraft:empty".equals(spawnAnchor.get("start_pool").getAsString()),
                "Spawn exclusion marker must use minecraft:empty and place no blocks");

        BlockPos spawn = level.getRespawnData().pos();
        int spawnChunkX = spawn.getX() >> 4;
        int spawnChunkZ = spawn.getZ() >> 4;
        int nearChunkX = spawnChunkX + 71;
        int farChunkX = spawnChunkX + 74;
        helper.assertTrue(!SanctuaryService.isSanctuaryPlacementAllowedForGameTest(
                        nearChunkX, spawnChunkZ, spawn),
                "A Sanctuary candidate whose footprint can enter the 1,000-block spawn radius must be rejected");
        helper.assertTrue(SanctuaryService.isSanctuaryPlacementAllowedForGameTest(
                        farChunkX, spawnChunkZ, spawn),
                "A Sanctuary candidate whose complete footprint is beyond 1,000 blocks should be allowed");
        helper.assertTrue(!SanctuaryService.isSanctuaryPlacementAllowed(nearChunkX, spawnChunkZ),
                "The server's cached world spawn must drive the live exclusion check");

        var sanctuarySetHolder = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET)
                .getOrThrow(SANCTUARY_SET_KEY);
        RandomSpreadStructurePlacement sanctuaryPlacement =
                (RandomSpreadStructurePlacement) sanctuarySetHolder.value().placement();
        ChunkGeneratorStructureState generatorState = level.getChunkSource().getGeneratorState();
        helper.assertTrue(!sanctuaryPlacement.applyInteractionsWithOtherStructures(
                        generatorState, nearChunkX, spawnChunkZ),
                "Vanilla exclusion_zone hook must reject Sanctuary placements inside the spawn safety radius");
        helper.assertTrue(sanctuaryPlacement.applyInteractionsWithOtherStructures(
                        generatorState, farChunkX, spawnChunkZ),
                "Vanilla exclusion_zone hook must allow Sanctuary placements beyond the safe radius");
        helper.succeed();
    }

    @GameTest
    public void sanctuaryTemplateKeepsItsEntityAndDoesNotDuplicateTheSwordDisplay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructureTemplateManager manager = level.getServer().getStructureTemplateManager();
        StructureTemplate template = manager.get(SANCTUARY_ID).orElseThrow(
                () -> new IllegalStateException("data/arcanevault/structure/sanctuary.nbt is missing"));
        CompoundTag savedTemplate = template.save(new CompoundTag());
        ListTag entities = savedTemplate.getListOrEmpty(StructureTemplate.ENTITIES_TAG);
        helper.assertTrue(!entities.isEmpty(), "Sanctuary template entity list must not be discarded");

        int swordDisplayCount = 0;
        for (int index = 0; index < entities.size(); index++) {
            CompoundTag entity = entities.getCompoundOrEmpty(index)
                    .getCompoundOrEmpty(StructureTemplate.ENTITY_TAG_NBT);
            if (!"minecraft:item_display".equals(entity.getStringOr("id", ""))) continue;
            String itemId = entity.getCompoundOrEmpty("item").getStringOr("id", "");
            if (itemId.endsWith("_sword")) swordDisplayCount++;
        }
        helper.assertTrue(swordDisplayCount == 1,
                "sanctuary.nbt must retain exactly one sword item_display; the generator must not add another");
        SinglePoolElement element = StructurePoolElement.single("arcanevault:sanctuary")
                .apply(StructureTemplatePool.Projection.RIGID);
        StructurePlaceSettings settings;
        try {
            Method getSettings = SinglePoolElement.class.getDeclaredMethod("getSettings",
                    Rotation.class, BoundingBox.class, LiquidSettings.class, boolean.class);
            getSettings.setAccessible(true);
            settings = (StructurePlaceSettings) getSettings.invoke(element,
                    Rotation.NONE, new BoundingBox(-16, -64, -16, 16, 320, 16),
                    LiquidSettings.APPLY_WATERLOGGING, false);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Could not inspect vanilla single_pool_element placement settings", exception);
        }
        helper.assertTrue(!settings.isIgnoreEntities() && settings.shouldFinalizeEntities(),
                "Vanilla single_pool_element must load and finalize entities from sanctuary.nbt");
        helper.succeed();
    }

    @GameTest
    public void sanctuarySupportColumnsFillOnlyAirAndStopAtFirstSolidBlock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(2, 6, 2));
        BlockPos firstSolid = base.below(4);
        level.setBlock(base, Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(base.below(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(base.below(2), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(base.below(3), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(firstSolid, Blocks.DEEPSLATE.defaultBlockState(), 3);

        int filled = SanctuaryService.fillSupportColumnBelowLowestBlockForGameTest(
                level, base.getX(), base.getZ(), base.getY() - 2, base.getY() + 4);
        helper.assertTrue(filled == 3, "Support column must fill every air block below the base");
        helper.assertTrue(level.getBlockState(base.below()).is(Blocks.STONE)
                        && level.getBlockState(base.below(2)).is(Blocks.STONE)
                        && level.getBlockState(base.below(3)).is(Blocks.STONE),
                "Support column must use minecraft:stone");
        helper.assertTrue(level.getBlockState(firstSolid).is(Blocks.DEEPSLATE),
                "Support column must stop at the first non-air block without overwriting it");
        helper.succeed();
    }

    @GameTest
    public void sanctuaryMarkerSelectionUsesTemplateCenterWithoutFixedY(GameTestHelper helper) {
        BoundingBox bounds = new BoundingBox(0, 0, 0, 20, 80, 20);
        List<BlockPos> markers = List.of(
                new BlockPos(1, 1, 1),
                new BlockPos(10, 39, 10),
                new BlockPos(19, 79, 19));
        BlockPos selected = SanctuaryService.selectDynamicAnchorForGameTest(markers, bounds);
        helper.assertTrue(new BlockPos(10, 39, 10).equals(selected),
                "Sanctuary marker must be selected by 3D template center, not a fixed Y coordinate");
        helper.succeed();
    }

    @GameTest
    public void sanctuaryMarkerDetectionUsesActualCryingObsidianY(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos marker = helper.absolutePos(new BlockPos(2, 9, 2));
        BlockPos unrelated = helper.absolutePos(new BlockPos(4, 9, 2));
        level.setBlock(marker, Blocks.CRYING_OBSIDIAN.defaultBlockState(), 3);
        level.setBlock(unrelated, Blocks.CRYING_OBSIDIAN.defaultBlockState(), 3);

        SanctuarySavedData.Site legacySite = new SanctuarySavedData.Site(
                marker.getX(), marker.getY(), marker.getZ(),
                marker.getX(), marker.getY(), marker.getZ(),
                1, 1, 1, 0L, java.util.List.of(), false, false, false);
        helper.assertTrue(SanctuarySavedData.get(level.getServer()).addSite(legacySite),
                "Test legacy marker could not be registered");
        helper.assertTrue(SanctuaryService.isGateAnchorAt(level, marker),
                "Crying obsidian marker must be detected at its actual world Y");
        helper.assertTrue(!SanctuaryService.isGateAnchorAt(level, unrelated),
                "Unregistered crying obsidian must not be treated as a Sanctuary marker");
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }

    private static JsonObject readJson(ServerLevel level, String path) {
        Identifier id = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, path);
        Resource resource = level.getServer().getResourceManager().getResource(id).orElseThrow(
                () -> new IllegalStateException("Missing data resource " + id));
        try (Reader reader = resource.openAsReader()) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read data resource " + id, exception);
        }
    }
}
