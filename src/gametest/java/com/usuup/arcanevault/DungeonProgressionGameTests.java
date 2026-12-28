package com.usuup.arcanevault;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;

import java.util.Map;

/** Regression tests for A100's time-based difficulty and Unbound Trait stacking. */
public final class DungeonProgressionGameTests {
    @GameTest
    public void dungeonDifficultyAdvancesEveryTenMinutesAndKeepsLevelsUnbounded(GameTestHelper helper) {
        helper.assertTrue(DungeonProgressionService.difficultyStageForElapsedTicksForGameTest(0L) == 1L,
                "A fresh Dungeon run must begin at Difficulty Stage 1.");
        helper.assertTrue(DungeonProgressionService.difficultyStageForElapsedTicksForGameTest(11_999L) == 1L,
                "The first difficulty stage must last the complete ten-minute interval.");
        helper.assertTrue(DungeonProgressionService.difficultyStageForElapsedTicksForGameTest(12_000L) == 2L
                        && DungeonProgressionService.difficultyStageForElapsedTicksForGameTest(24_000L) == 3L,
                "Difficulty must advance exactly once at each completed ten-minute boundary.");
        helper.assertTrue(DungeonProgressionService.encounterLevelForElapsedTicksForGameTest(35, 0L) == 35
                        && DungeonProgressionService.encounterLevelForElapsedTicksForGameTest(35, 12_000L) == 37
                        && DungeonProgressionService.encounterLevelForElapsedTicksForGameTest(35, 36_000L) == 41
                        && DungeonProgressionService.encounterLevelForElapsedTicksForGameTest(100_000, 120_000L) == 100_020,
                "Each completed interval must add two encounter levels without replacing the player's Depth.");
        helper.assertTrue(DungeonMobService.levelForDepthForGameTest(51) == 51
                        && DungeonMobService.levelForDepthForGameTest(Integer.MAX_VALUE) == Integer.MAX_VALUE,
                "Dungeon mob level must not stop at the old level-50 gameplay cap.");
        helper.succeed();
    }

    @GameTest
    public void mythicDungeonTraitsAllowRepeatedInstancesWithoutASelectionCap(GameTestHelper helper) {
        Map<String, Integer> traits = DungeonMobService.selectTraitCountsForGameTest(
                "MYTHIC", 1_000, RandomSource.create(100L));
        int total = traits.values().stream().mapToInt(Integer::intValue).sum();
        helper.assertTrue(total == DungeonMobService.traitCountForGameTest("MYTHIC", 1_000, 0),
                "Every Mythic Trait instance requested by the level-based roll must be retained.");
        helper.assertTrue(traits.size() <= 6 && traits.values().stream().anyMatch(count -> count > 1),
                "Trait selection must use replacement so the same Trait can appear multiple times.");
        helper.succeed();
    }

    @GameTest
    public void dungeonMobProgressionUsesFloatingNameplateInsteadOfVanillaLabel(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos spawn = helper.absolutePos(new BlockPos(2, 1, 2));
        level.setBlock(spawn.below(), Blocks.STONE.defaultBlockState(), 3);
        Mob mob = EntityTypes.ZOMBIE.spawn(level, spawn, EntitySpawnReason.EVENT);
        helper.assertTrue(mob != null, "The fixture Zombie must spawn.");
        DungeonMobService.applyTraitForGameTest(mob, "SWIFT", 3);
        DungeonMobService.applyProgressionForGameTest(mob, 1_000, RandomSource.create(2L));
        helper.assertTrue(DungeonMobService.traitCountForGameTest(mob, "SWIFT") >= 3
                        && mob.getCustomName() != null
                        && mob.getCustomName().getString().contains("Riftstalker ×")
                        && !DungeonMobService.hasVanillaNameplateForGameTest(mob),
                "Duplicate Traits must be retained in the visible variant name while vanilla labels stay disabled.");
        mob.discard();
        helper.succeed();
    }
}
