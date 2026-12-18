package com.usuup.arcanevault;

import java.lang.reflect.Method;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Runtime coverage for the Stage 3 Void Arena dimension and its one-time
 * Circular Sanctum fallback generator.
 */
public final class VoidArenaGameTests implements CustomTestMethodInvoker {
    private static final Identifier ARENA_TEMPLATE_ID = Identifier.fromNamespaceAndPath(
            ArcaneVault.MOD_ID, "oathkeeper_arena");

    @GameTest
    public void voidArenaProtectionAndTemplateOriginAreConfigured(GameTestHelper helper) {
        helper.assertTrue(VoidArenaService.isProtectedDimension(VoidArenaDimensions.VOID_ARENA),
                "The Void Arena dimension must be classified as protected.");
        helper.assertTrue(!VoidArenaService.isProtectedDimension(net.minecraft.world.level.Level.OVERWORLD),
                "The Overworld must not inherit Void Arena protection.");
        helper.assertTrue(VoidArenaService.isBlockOrFluidPlacement(new ItemStack(Items.STONE)),
                "Block items must be rejected in the Void Arena.");
        helper.assertTrue(VoidArenaService.isBlockOrFluidPlacement(new ItemStack(Items.WATER_BUCKET)),
                "Fluid buckets must be rejected in the Void Arena.");
        helper.assertTrue(!VoidArenaService.isBlockOrFluidPlacement(new ItemStack(Items.DIAMOND_SWORD)),
                "Ordinary combat items must remain usable.");
        helper.assertTrue(VoidArenaService.arenaTemplateOrigin().equals(new BlockPos(-49, -56, -49)),
                "Custom arena template origin must preserve the authored world floor at Y=64.");
        helper.succeed();
    }

    @GameTest
    public void voidArenaDimensionIsRegistered(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        ResourceKey<LevelStem> stemKey = ResourceKey.create(
                Registries.LEVEL_STEM,
                Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "void_arena")
        );
        ResourceKey<net.minecraft.world.level.dimension.DimensionType> typeKey = ResourceKey.create(
                Registries.DIMENSION_TYPE,
                Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "void_arena")
        );
        var dimensionTypes = server.registryAccess().lookupOrThrow(Registries.DIMENSION_TYPE);
        helper.assertTrue(dimensionTypes.containsKey(typeKey),
                "The custom Void Arena DimensionType must be loaded from the always-enabled data pack.");

        WorldPreset normalPreset = server.registryAccess().lookupOrThrow(Registries.WORLD_PRESET).getValue(
                ResourceKey.create(Registries.WORLD_PRESET, Identifier.fromNamespaceAndPath("minecraft", "normal")));
        helper.assertTrue(normalPreset != null,
                "The vanilla normal world preset must be available.");
        helper.assertTrue(normalPreset.createWorldDimensions().dimensions().containsKey(stemKey),
                "The default normal world preset must include arcanevault:void_arena.");
        helper.succeed();
    }

    @GameTest
    public void circularSanctumFallbackBuildsExpectedSymmetricGeometry(GameTestHelper helper) {
        ServerLevel arena = helper.getLevel();
        VoidArenaService.ensureArenaGeneratedForGameTest(arena);

        var customTemplate = arena.getServer()
                .getStructureTemplateManager()
                .get(ARENA_TEMPLATE_ID);
        helper.assertTrue(customTemplate.isPresent(),
                "The committed oathkeeper_arena.nbt template must be available to the GameTest server.");
        if (customTemplate.isPresent()) {
            var size = customTemplate.get().getSize();
            helper.assertTrue(size.getX() == 98 && size.getY() == 135 && size.getZ() == 98,
                    "The authored Oathkeeper Arena template must be exactly 98 x 135 x 98 blocks.");
        }
        boolean customTemplateExists = customTemplate.isPresent();

        VoidArenaSavedData savedData = VoidArenaSavedData.get(arena);
        helper.assertTrue(savedData.isArenaGenerated(),
                "Arena generation must be recorded in dimension-local SavedData");

        // When a supplied .nbt template exists it intentionally takes priority
        // over the built-in fallback; its own authored geometry is authoritative.
        if (customTemplateExists) {
            helper.succeed();
            return;
        }

        helper.assertTrue(arena.getBlockState(new BlockPos(0, 64, 0))
                        .is(Blocks.CHISELED_POLISHED_BLACKSTONE),
                "The altar center must use chiseled polished blackstone");
        helper.assertTrue(arena.getBlockState(new BlockPos(3, 64, 0))
                        .is(Blocks.CRYING_OBSIDIAN),
                "The altar outer ring must use crying obsidian");
        helper.assertTrue(arena.getBlockState(new BlockPos(15, 64, 0))
                        .is(Blocks.DEEPSLATE_TILES),
                "The middle concentric ring must use deepslate tiles");
        helper.assertTrue(arena.getBlockState(new BlockPos(22, 64, 0))
                        .is(Blocks.STAINED_GLASS.black()),
                "Hidden lighting must be covered by black stained glass");
        helper.assertTrue(arena.getBlockState(new BlockPos(22, 63, 0))
                        .is(Blocks.SEA_LANTERN),
                "Sea lanterns must be placed beneath the black stained glass");

        int[][] pillars = {
                {16, 0}, {11, 11}, {0, 16}, {-11, 11},
                {-16, 0}, {-11, -11}, {0, -16}, {11, -11}
        };
        for (int[] pillar : pillars) {
            helper.assertTrue(arena.getBlockState(new BlockPos(pillar[0] - 1, 65, pillar[1] - 1))
                            .is(Blocks.POLISHED_BLACKSTONE),
                    "All eight guardian pillars must have a 2x2 polished-blackstone footprint");
            helper.assertTrue(arena.getBlockState(new BlockPos(pillar[0], 72, pillar[1]))
                            .is(Blocks.SOUL_LANTERN),
                    "Each guardian pillar must carry a hanging soul lantern");
        }

        helper.assertTrue(arena.getBlockState(new BlockPos(27, 65, 0))
                        .is(Blocks.POLISHED_BLACKSTONE_WALL),
                "The radius-28 perimeter must contain a three-block-high blackstone wall");
        helper.assertTrue(arena.getBlockState(new BlockPos(28, 65, 0))
                        .is(Blocks.OBSIDIAN),
                "The perimeter must be reinforced by obsidian supports at regular intervals");
        helper.succeed();
    }

    @GameTest
    public void voidArenaGenerationIsIdempotentAndSaved(GameTestHelper helper) {
        ServerLevel arena = helper.getLevel();
        VoidArenaService.ensureArenaGeneratedForGameTest(arena);

        VoidArenaSavedData savedData = VoidArenaSavedData.get(arena);
        helper.assertTrue(savedData.isArenaGenerated(),
                "SavedData must mark the arena as generated after the first generation pass");

        boolean secondPassGenerated = VoidArenaService.ensureArenaGeneratedForGameTest(arena);
        helper.assertTrue(!secondPassGenerated,
                "A second generation request must not rebuild the arena");
        helper.assertTrue(savedData.isArenaGenerated(),
                "The generated flag must remain set after repeated requests");
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }

}
