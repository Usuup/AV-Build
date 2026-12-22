package com.usuup.arcanevault;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

public final class OverworldSanctuaryGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void sanctuaryLazyGenerationUsesFiveHundredTwelveBlockTriggerAndStickyStartedState(GameTestHelper helper) {
        BlockPos sanctuary = new BlockPos(8_000, 70, -3_000);
        BlockPos outside = new BlockPos(8_000, 70, -2_487);
        BlockPos boundary = new BlockPos(8_000, 70, -2_488);
        helper.assertTrue(!OverworldSanctuaryService.isWithinGenerationDistanceForGameTest(sanctuary, outside),
                "A player 513 blocks away must not start Sanctuary generation.");
        helper.assertTrue(OverworldSanctuaryService.isWithinGenerationDistanceForGameTest(sanctuary, boundary),
                "A player exactly 512 horizontal blocks away must start Sanctuary generation.");

        OverworldSanctuarySavedData data = OverworldSanctuarySavedData.get(helper.getLevel().getServer());
        int x = 18_765, y = 70, z = -12_345;
        helper.assertTrue(data.addPlan(x, y, z, 0x512L), "A pending Sanctuary plan must be saved.");
        helper.assertTrue(!data.isGenerationStarted(x, y, z),
                "A newly saved plan must remain dormant until the trigger is reached.");
        helper.assertTrue(data.markGenerationStarted(x, y, z) && data.isGenerationStarted(x, y, z),
                "Crossing the trigger must persist the started state.");
        helper.assertTrue(!data.markGenerationStarted(x, y, z),
                "Once started, generation state must remain sticky and cannot be reset by leaving the area.");
        helper.succeed();
    }

    @GameTest
    public void sanctuaryPlacementRequiresFiveThousandBlocksFromSpawnAndOtherSanctuaries(GameTestHelper helper) {
        BlockPos spawn = new BlockPos(0, 64, 0);
        var existing = List.of(new OverworldSanctuarySavedData.Location(10_000, 64, 0));
        helper.assertTrue(!OverworldSanctuaryService.isLocationAllowedForGameTest(
                        new BlockPos(4_999, 64, 0), spawn, List.of()),
                "A Sanctuary cannot be planned within 5,000 horizontal blocks of world spawn.");
        helper.assertTrue(OverworldSanctuaryService.isLocationAllowedForGameTest(
                        new BlockPos(5_000, 64, 0), spawn, List.of()),
                "Exactly 5,000 blocks from world spawn is a valid minimum distance.");
        helper.assertTrue(!OverworldSanctuaryService.isLocationAllowedForGameTest(
                        new BlockPos(5_001, 64, 0), spawn, existing),
                "A new Sanctuary must also be at least 5,000 blocks from every recorded Sanctuary.");
        helper.assertTrue(OverworldSanctuaryService.isLocationAllowedForGameTest(
                        new BlockPos(15_000, 64, 0), spawn, existing),
                "A site exactly 5,000 blocks from the nearest existing Sanctuary is valid.");
        helper.succeed();
    }

    @GameTest
    public void sanctuaryFootprintKeepsFiveHundredBlockPlayerClearance(GameTestHelper helper) {
        BlockPos center = new BlockPos(0, 64, 0);
        BlockPos gateCenter = OverworldSanctuaryService.gateAnchorForGameTest(center);
        BlockPos exactBoundary = new BlockPos(gateCenter.getX(), 64,
                gateCenter.getZ() + OverworldSanctuaryService.SCATTER_FIELD_HALF + 500);
        BlockPos oneBlockInside = exactBoundary.north();

        helper.assertTrue(OverworldSanctuaryService.isFootprintAtLeastDistanceFromPlayerForGameTest(center, exactBoundary),
                "A player exactly 500 blocks from the nearest edge is allowed.");
        helper.assertTrue(!OverworldSanctuaryService.isFootprintAtLeastDistanceFromPlayerForGameTest(center, oneBlockInside),
                "A player 499 blocks from the nearest edge must reject the Sanctuary plan.");
        helper.assertTrue(!OverworldSanctuaryService.isFootprintAtLeastDistanceFromPlayerForGameTest(center, gateCenter),
                "A player inside the scattered field must reject the Sanctuary plan.");
        helper.succeed();
    }

    @GameTest
    public void sanctuaryScattersFourHundredFiveByFiveFragmentsAroundCentralGateClearance(GameTestHelper helper) {
        long seed = 0x5CA77E2L;
        BlockPos center = new BlockPos(12_000, 70, -8_000);
        Set<Long> occupiedSlots = new HashSet<>();

        for (int fragment = 0; fragment < 400; fragment++) {
            BlockPos slot = OverworldSanctuaryService.scatterSlotForGameTest(seed, fragment);
            long key = ((long) slot.getX() << 32) ^ (slot.getZ() & 0xffffffffL);
            helper.assertTrue(occupiedSlots.add(key), "Every source fragment must receive a unique scatter slot.");
            helper.assertTrue(slot.getX() >= 0 && slot.getX() < 21 && slot.getZ() >= 0 && slot.getZ() < 21,
                    "Scatter slots must stay inside the 21 x 21 placement grid.");
            helper.assertTrue(!(slot.getX() >= 9 && slot.getX() <= 11 && slot.getZ() >= 9 && slot.getZ() <= 11),
                    "The central 3 x 3 slots must remain clear for the Gate landmark.");

            int sourceTileX = fragment % OverworldSanctuaryService.SOURCE_TILE_COUNT;
            int sourceTileZ = fragment / OverworldSanctuaryService.SOURCE_TILE_COUNT;
            int sourceWidth = sourceTileX == 19 ? 3 : 5;
            int sourceDepth = sourceTileZ == 19 ? 3 : 5;
            BlockPos first = OverworldSanctuaryService.fragmentPositionForGameTest(center, seed, fragment, 0, 0, 0);
            BlockPos last = OverworldSanctuaryService.fragmentPositionForGameTest(
                    center, seed, fragment, sourceWidth - 1, 14, sourceDepth - 1);
            helper.assertTrue(last.getX() - first.getX() == sourceWidth - 1
                            && last.getZ() - first.getZ() == sourceDepth - 1,
                    "Every source tile retains its exact 5 x 5 footprint, with the original 3-block edge remainder.");
            helper.assertTrue(first.getY() == center.getY() && last.getY() == center.getY() + 14,
                    "Every fragment uses the same floor Y and preserves the template's 15 visible layers.");
        }

        helper.assertTrue(OverworldSanctuaryService.SCATTER_SLOT_SPACING
                        - OverworldSanctuaryService.FRAGMENT_SIZE == 2,
                "A 7-block slot pitch around 5-block tiles must leave a 2-block minimum gap.");
        helper.assertTrue(21 * 21 - 3 * 3 - 400 == 32 && occupiedSlots.size() == 400,
                "All 400 source fragments must be represented; 32 extra slots remain empty for irregular spacing.");
        helper.succeed();
    }

    @GameTest
    public void sanctuaryTemplateAndSavedDataRetainSourceAndChunkProgress(GameTestHelper helper) {
        var template = helper.getLevel().getServer().getStructureTemplateManager()
                .get(net.minecraft.resources.Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "oathkeeper_arena"));
        helper.assertTrue(template.isPresent(), "The authored oathkeeper_arena template must remain available.");
        if (template.isPresent()) {
            var size = template.get().getSize();
            helper.assertTrue(size.getX() == 98 && size.getY() == 135 && size.getZ() == 98,
                    "The original 98 x 135 x 98 template must remain unchanged.");
        }

        OverworldSanctuarySavedData data = OverworldSanctuarySavedData.get(helper.getLevel().getServer());
        int beforeLocations = data.getLocations().size();
        int beforePlans = data.getPlans().size();
        helper.assertTrue(data.addPlan(17_321, 70, -9_876, 0x5CA77E2L),
                "A new scattered Sanctuary plan must be persisted.");
        helper.assertTrue(data.getLocations().size() == beforeLocations + 1
                        && data.getPlans().size() == beforePlans + 1,
                "Pending plans must appear in the saved Sanctuary location index.");
        helper.assertTrue(data.markFragmentGenerated(17_321, 70, -9_876, 42)
                        && data.isFragmentGenerated(17_321, 70, -9_876, 42),
                "Completed fragment IDs must be persisted to prevent duplicate placement.");
        helper.assertTrue(!data.markFragmentGenerated(17_321, 70, -9_876, 42),
                "A completed fragment must not be marked or placed a second time.");
        helper.succeed();
    }

    @GameTest
    public void sanctuaryFragmentPlacementPreservesSolidWorldBlocksAndLanternPolicy(GameTestHelper helper) {
        helper.assertTrue(OverworldSanctuaryService.canPlaceFragmentBlockForGameTest(Blocks.AIR.defaultBlockState()),
                "Fragments may fill empty world positions.");
        helper.assertTrue(!OverworldSanctuaryService.canPlaceFragmentBlockForGameTest(Blocks.STONE.defaultBlockState())
                        && !OverworldSanctuaryService.canPlaceFragmentBlockForGameTest(Blocks.DIAMOND_BLOCK.defaultBlockState()),
                "Fragments must never overwrite existing solid terrain or player-built blocks.");
        helper.assertTrue(!OverworldSanctuaryService.shouldIncludeTemplateBlockForGameTest(Blocks.AIR)
                        && !OverworldSanctuaryService.shouldIncludeTemplateBlockForGameTest(Blocks.LANTERN)
                        && OverworldSanctuaryService.shouldIncludeTemplateBlockForGameTest(Blocks.SOUL_LANTERN),
                "Air and ordinary lanterns are omitted, while authored Soul Lanterns are preserved.");
        helper.succeed();
    }

    @GameTest
    public void sanctuaryBuildsFiveUnlitOathboundGateEmblemsAndCentralSwordLandmark(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(20, 20, 20));
        OverworldSanctuaryService.placeOathboundGateForGameTest(level, center);
        BlockPos anchor = OverworldSanctuaryService.gateAnchorForGameTest(center);

        helper.assertTrue(level.getBlockState(anchor).is(Blocks.CRYING_OBSIDIAN),
                "The Gate must expose a stable crying-obsidian interaction pedestal.");
        helper.assertTrue(level.getBlockState(anchor.below()).is(Blocks.GOLD_BLOCK),
                "The Gate pedestal must stand on a Gold Block base.");
        for (int i = 0; i < 5; i++) {
            BlockPos rune = anchor.offset(i - 2, 4, 0);
            helper.assertTrue(level.getBlockState(rune).is(Blocks.REDSTONE_LAMP)
                            && !level.getBlockState(rune).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT),
                    "The five Oath emblems must begin unlit.");
        }

        AABB swordArea = new AABB(anchor.getX() - 1, anchor.getY(), anchor.getZ() - 1,
                anchor.getX() + 2, anchor.getY() + 3, anchor.getZ() + 2);
        helper.runAtTickTime(1, () -> {
            var swords = level.getEntitiesOfClass(Display.ItemDisplay.class, swordArea,
                    entity -> entity.hasCustomName()
                            && "ArcaneVault Sanctuary Gate Sword".equals(entity.getCustomName().getString()));
            helper.assertTrue(!swords.isEmpty(),
                    "The persistent Netherite Sword display entity must stand above the central pedestal.");
            helper.succeed();
        });
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }

    @GameTest
    public void chunkLoadCallbackOnlyQueuesDeferredWorkAndNeverLoadsDistantChunks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        net.minecraft.world.level.ChunkPos distantChunk = new net.minecraft.world.level.ChunkPos(5_000 >> 4, 5_000 >> 4);
        int before = OverworldSanctuaryService.queuedChunkLoadCountForGameTest();

        helper.assertTrue(OverworldSanctuaryService.queueChunkLoadCandidateForGameTest(distantChunk),
                "A distant CHUNK_LOAD candidate must be queued without reading or placing world blocks.");
        helper.assertTrue(OverworldSanctuaryService.queuedChunkLoadCountForGameTest() == before + 1,
                "The callback path must only add one deduplicated queue entry.");
        helper.assertTrue(!OverworldSanctuaryService.isAreaLoadedForGameTest(
                        level, 5_000, 5_000, 5_004, 5_004, 64),
                "An unloaded distant footprint must be rejected by getChunkNow without force-loading it.");
        helper.succeed();
    }

}
