package com.usuup.arcanevault;

import java.lang.reflect.Method;
import java.util.List;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;

public final class OverworldSanctuaryGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void sanctuaryPlacementRequiresFiveThousandBlocksFromSpawnAndOtherSanctuaries(GameTestHelper helper) {
        BlockPos spawn = new BlockPos(0, 64, 0);
        var existing = List.of(new OverworldSanctuarySavedData.Location(10_000, 64, 0));
        helper.assertTrue(!OverworldSanctuaryService.isLocationAllowedForGameTest(
                        new BlockPos(4_999, 64, 0), spawn, List.of()),
                "A Sanctuary cannot be placed within 5,000 horizontal blocks of world spawn.");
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
    public void sanctuaryTemplateUsesAuthoredDimensionsAndSavedDataStoresLocations(GameTestHelper helper) {
        var template = helper.getLevel().getServer().getStructureTemplateManager()
                .get(net.minecraft.resources.Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "oathkeeper_arena"));
        helper.assertTrue(template.isPresent(), "The authored oathkeeper_arena template must be available.");
        if (template.isPresent()) {
            var size = template.get().getSize();
            helper.assertTrue(size.getX() == 98 && size.getY() == 135 && size.getZ() == 98,
                    "Overworld Sanctuary must reuse the untouched 98 x 135 x 98 template.");
        }
        OverworldSanctuarySavedData data = OverworldSanctuarySavedData.get(helper.getLevel().getServer());
        int before = data.getLocations().size();
        helper.assertTrue(data.addLocation(7_000, 70, 0) && data.getLocations().size() == before + 1,
                "Every generated Overworld Sanctuary coordinate must be persisted in SavedData.");
        helper.succeed();
    }

    @GameTest
    public void sanctuaryPostProcessingRemovesOrdinaryLanternsAndPlantsSevenBlockFloorGrid(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(20, 20, 20));
        BlockPos center = origin.offset(49, 120, 49);
        BlockPos ordinaryLantern = origin.offset(1, 121, 1);
        BlockPos soulLantern = origin.offset(2, 121, 2);
        level.setBlock(ordinaryLantern, Blocks.LANTERN.defaultBlockState(), 3);
        level.setBlock(soulLantern, Blocks.SOUL_LANTERN.defaultBlockState()
                .setValue(LanternBlock.HANGING, true), 3);
        BlockPos gridFloor = new BlockPos(origin.getX(), center.getY(), origin.getZ());
        level.setBlock(gridFloor, Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(gridFloor.above(), Blocks.AIR.defaultBlockState(), 3);

        OverworldSanctuaryService.applyTemplatePostProcessingForGameTest(level, origin, center);

        helper.assertTrue(level.getBlockState(ordinaryLantern).isAir(),
                "Ordinary minecraft:lantern blocks must be removed from the Overworld Sanctuary.");
        helper.assertTrue(level.getBlockState(soulLantern).is(Blocks.SOUL_LANTERN)
                        && level.getBlockState(soulLantern).getValue(LanternBlock.HANGING),
                "Soul Lanterns must remain untouched by Sanctuary cleanup.");
        helper.assertTrue(level.getBlockState(gridFloor).equals(Blocks.STAINED_GLASS.black().defaultBlockState())
                        && level.getBlockState(gridFloor.below()).is(Blocks.REDSTONE_LAMP)
                        && level.getBlockState(gridFloor.below()).getValue(RedstoneLampBlock.LIT)
                        && level.getBlockState(gridFloor.below(2)).is(Blocks.REDSTONE_BLOCK),
                "The floor grid must place Redstone Block, lit Redstone Lamp, and flush Black Stained Glass.");
        helper.succeed();
    }

    @GameTest
    public void sanctuaryBuildsFiveUnlitOathboundGateEmblems(GameTestHelper helper) {
        ServerLevel level=helper.getLevel();
        BlockPos center=helper.absolutePos(new BlockPos(20,20,20));
        OverworldSanctuaryService.placeOathboundGateForGameTest(level,center);
        BlockPos anchor=OverworldSanctuaryService.gateAnchorForGameTest(center);
        helper.assertTrue(level.getBlockState(anchor).is(Blocks.CRYING_OBSIDIAN),
                "The Gate must expose a stable crying-obsidian interaction anchor.");
        for(int i=0;i<5;i++){
            BlockPos rune=anchor.offset(i-2,4,0);
            helper.assertTrue(level.getBlockState(rune).is(Blocks.REDSTONE_LAMP)
                            && !level.getBlockState(rune).getValue(RedstoneLampBlock.LIT),
                    "The five Oath emblems must begin unlit.");
        }
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
