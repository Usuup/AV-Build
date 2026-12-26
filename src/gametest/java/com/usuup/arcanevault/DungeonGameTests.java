package com.usuup.arcanevault;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.presets.WorldPreset;

/** Runtime coverage for the dedicated Dungeon dimension and temporary arrival platform. */
public final class DungeonGameTests {
    @GameTest
    public void dungeonDimensionIsRegisteredInTheNormalWorldPreset(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        ResourceKey<LevelStem> stemKey = ResourceKey.create(
                Registries.LEVEL_STEM,
                Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon")
        );
        ResourceKey<DimensionType> typeKey = ResourceKey.create(
                Registries.DIMENSION_TYPE,
                Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon")
        );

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
    public void dungeonArrivalPlatformProvidesSafeTwoBlockHeadroom(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos feet = helper.absolutePos(new BlockPos(10, 64, 10));
        level.setBlock(feet.below(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(feet, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(feet.above(), Blocks.AIR.defaultBlockState(), 3);

        DungeonService.createArrivalPlatformForGameTest(level, feet);
        BlockPos safeSpawn = DungeonService.findSafeSpawnForGameTest(level, feet);

        helper.assertTrue(level.getBlockState(feet.below()).is(Blocks.POLISHED_BLACKSTONE_BRICKS),
                "A missing center floor must receive the temporary polished blackstone arrival platform.");
        helper.assertTrue(safeSpawn != null && safeSpawn.equals(feet),
                "The preferred spawn must be selected when it has solid support and two air blocks.");
        helper.assertTrue(level.getBlockState(feet).isAir() && level.getBlockState(feet.above()).isAir(),
                "The arrival platform must preserve two blocks of player headroom.");

        level.setBlock(feet.below(), Blocks.STONE.defaultBlockState(), 3);
        DungeonService.createArrivalPlatformForGameTest(level, feet);
        helper.assertTrue(level.getBlockState(feet.below()).is(Blocks.STONE),
                "An existing solid room floor must never be overwritten by the temporary platform.");
        helper.succeed();
    }
}
