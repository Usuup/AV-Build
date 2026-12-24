package com.usuup.arcanevault;

import java.lang.reflect.Method;
import java.util.List;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

public final class SanctuaryGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void sanctuaryAnchorIsSelectedFromCryingObsidianAtItsActualVerticalPosition(GameTestHelper helper) {
        List<BlockPos> markers = List.of(
                new BlockPos(1, 2, 1),
                new BlockPos(4, 8, 4),
                new BlockPos(7, 1, 7));
        BlockPos selected = SanctuaryService.selectAnchorLocalForGameTest(markers, 9, 11, 9);
        helper.assertTrue(new BlockPos(4, 8, 4).equals(selected),
                "The anchor must be selected from the crying-obsidian marker nearest the template's geometric center, including its actual Y coordinate.");
        helper.assertTrue(selected.getY() == 8,
                "Anchor detection must not assume a fixed local Y value.");
        helper.succeed();
    }

    @GameTest
    public void sanctuaryMustBeAtLeastOneThousandBlocksFromWorldSpawn(GameTestHelper helper) {
        BlockPos spawn = new BlockPos(0, 64, 0);
        helper.assertTrue(!SanctuaryService.isLocationAllowedForGameTest(
                        new BlockPos(999, 140, 0), spawn),
                "A Sanctuary marker 999 horizontal blocks from world spawn must be rejected.");
        helper.assertTrue(SanctuaryService.isLocationAllowedForGameTest(
                        new BlockPos(1_000, -20, 0), spawn),
                "A Sanctuary marker exactly 1,000 horizontal blocks from world spawn must be accepted regardless of Y.");
        helper.succeed();
    }

    @GameTest
    public void sanctuaryGenerationUsesStickyFiveHundredTwelveBlockTrigger(GameTestHelper helper) {
        BlockPos anchor = new BlockPos(8_000, 88, -3_000);
        BlockPos outside = new BlockPos(8_000, -40, -2_487);
        BlockPos boundary = new BlockPos(8_000, 240, -2_488);
        helper.assertTrue(!SanctuaryService.isWithinGenerationDistanceForGameTest(anchor, outside),
                "A player 513 horizontal blocks away must not start Sanctuary generation.");
        helper.assertTrue(SanctuaryService.isWithinGenerationDistanceForGameTest(anchor, boundary),
                "A player exactly 512 horizontal blocks away must start Sanctuary generation.");
        helper.succeed();
    }

    @GameTest
    public void sanctuaryKeepsFiveHundredBlockPlayerClearanceFromTheWholeFootprint(GameTestHelper helper) {
        BlockPos origin = new BlockPos(10_000, 80, -10_000);
        BlockPos exactlyFiveHundred = new BlockPos(10_000, 80, -9_481);
        BlockPos fourHundredNinetyNine = new BlockPos(10_000, 80, -9_482);
        helper.assertTrue(SanctuaryService.isFootprintAtLeastDistanceFromPlayerForGameTest(
                        origin, 20, 20, exactlyFiveHundred),
                "A player exactly 500 blocks from the footprint edge is allowed.");
        helper.assertTrue(!SanctuaryService.isFootprintAtLeastDistanceFromPlayerForGameTest(
                        origin, 20, 20, fourHundredNinetyNine),
                "A player 499 blocks from the footprint edge must defer generation.");
        helper.succeed();
    }

    @GameTest
    public void sanctuarySavedDataTracksAnchorAndIncrementalChunkProgress(GameTestHelper helper) {
        SanctuarySavedData data = SanctuarySavedData.get(helper.getLevel().getServer());
        BlockPos anchor = new BlockPos(31_117, 91, -27_319);
        SanctuarySavedData.Site site = new SanctuarySavedData.Site(
                anchor.getX(), anchor.getY(), anchor.getZ(),
                anchor.getX() - 4, anchor.getY() - 8, anchor.getZ() - 4,
                9, 17, 9, 0x5A7C0L, List.of(), false, false, false);
        helper.assertTrue(data.addSite(site), "A new Sanctuary site and its dynamically resolved anchor must be saved.");
        helper.assertTrue(data.hasAnchor(anchor), "The saved marker position must be discoverable by exact BlockPos.");
        helper.assertTrue(data.markGenerationStarted(anchor), "Entering the trigger radius must persist generationStarted.");
        long chunkKey = SanctuaryService.packChunkForGameTest(-123, 456);
        helper.assertTrue(data.markChunkGenerated(anchor, chunkKey),
                "A naturally loaded chunk must be recorded as completed.");
        helper.assertTrue(data.getSite(anchor).hasCompletedChunk(chunkKey),
                "Completed chunk progress must survive subsequent server ticks.");
        helper.assertTrue(!data.markChunkGenerated(anchor, chunkKey),
                "A completed chunk must not be recorded twice.");
        helper.succeed();
    }

    @GameTest
    public void sanctuaryMarkerActivationRequiresRegisteredCryingObsidianAndNeverCreatesSword(GameTestHelper helper) {
        BlockPos marker = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos unrelated = helper.absolutePos(new BlockPos(5, 2, 2));
        helper.getLevel().setBlock(marker, Blocks.CRYING_OBSIDIAN.defaultBlockState(), 3);
        helper.getLevel().setBlock(unrelated, Blocks.CRYING_OBSIDIAN.defaultBlockState(), 3);

        SanctuarySavedData data = SanctuarySavedData.get(helper.getLevel().getServer());
        data.addSite(new SanctuarySavedData.Site(marker.getX(), marker.getY(), marker.getZ(),
                marker.getX(), marker.getY(), marker.getZ(), 1, 1, 1, 1L, List.of(), true, true, true));

        helper.assertTrue(SanctuaryService.isGateAnchorAt(helper.getLevel(), marker),
                "Only the crying-obsidian block recorded as the Sanctuary structure marker may activate the Oathkeeper entry.");
        helper.assertTrue(!SanctuaryService.isGateAnchorAt(helper.getLevel(), unrelated),
                "Unregistered crying obsidian must not be mistaken for a Sanctuary marker.");

        AABB nearby = new AABB(marker.getX() - 4.0D, marker.getY() - 4.0D, marker.getZ() - 4.0D,
                marker.getX() + 5.0D, marker.getY() + 5.0D, marker.getZ() + 5.0D);
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(Display.ItemDisplay.class, nearby).isEmpty(),
                "Sanctuary registration and marker detection must never add or replace a sword display entity.");
        helper.succeed();
    }

    @GameTest
    public void sanctuaryPlacementOnlyReplacesAirOrReplaceableBlocks(GameTestHelper helper) {
        helper.assertTrue(SanctuaryService.canReplaceForGameTest(Blocks.AIR.defaultBlockState()),
                "Air is a valid placement target.");
        helper.assertTrue(SanctuaryService.canReplaceForGameTest(Blocks.SHORT_GRASS.defaultBlockState()),
                "Replaceable vegetation may be cleared for authored structure blocks.");
        helper.assertTrue(!SanctuaryService.canReplaceForGameTest(Blocks.STONE.defaultBlockState()),
                "Existing terrain blocks must not be overwritten.");
        helper.assertTrue(!SanctuaryService.canReplaceForGameTest(Blocks.DIAMOND_ORE.defaultBlockState()),
                "Ores must never be overwritten.");
        helper.assertTrue(!SanctuaryService.canReplaceForGameTest(Blocks.CRYING_OBSIDIAN.defaultBlockState()),
                "Existing crying obsidian and player-built marker blocks must be preserved.");
        helper.succeed();
    }

    @GameTest
    public void sanctuaryPreflightRejectsTheEntireSiteIfAnyTargetIsUnsafe(GameTestHelper helper) {
        List<net.minecraft.world.level.block.state.BlockState> safe = List.of(
                Blocks.AIR.defaultBlockState(), Blocks.SHORT_GRASS.defaultBlockState());
        List<net.minecraft.world.level.block.state.BlockState> unsafe = List.of(
                Blocks.AIR.defaultBlockState(), Blocks.DIAMOND_ORE.defaultBlockState());
        helper.assertTrue(SanctuaryService.canReplaceAllForGameTest(safe),
                "A complete template preflight may proceed when every target is air or replaceable vegetation.");
        helper.assertTrue(!SanctuaryService.canReplaceAllForGameTest(unsafe),
                "One occupied/ore position must reject the entire site before any chunk is placed.");
        helper.assertTrue(!SanctuaryService.canReplaceForGameTest(Blocks.WATER.defaultBlockState()),
                "Existing fluids must be preserved and must reject the candidate.");
        helper.succeed();
    }

    @GameTest
    public void sanctuaryChunkCoordinatesRoundTripForNegativeWorldPositions(GameTestHelper helper) {
        long key = SanctuaryService.packChunkForGameTest(-321, -654);
        var unpacked = SanctuaryService.unpackChunkForGameTest(key);
        helper.assertTrue(unpacked.x() == -321 && unpacked.z() == -654,
                "Saved chunk progress must preserve signed chunk coordinates.");
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
