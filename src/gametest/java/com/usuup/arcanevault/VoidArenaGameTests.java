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

/**
 * Runtime coverage for the Stage 3 Void Arena dimension and its one-time
 * Circular Sanctum fallback generator.
 */
public final class VoidArenaGameTests implements CustomTestMethodInvoker {
    private static final Identifier ARENA_TEMPLATE_ID = Identifier.fromNamespaceAndPath(
            ArcaneVault.MOD_ID, "oathkeeper_arena");

    @GameTest
    public void voidArenaDimensionIsRegistered(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        ResourceKey<LevelStem> stemKey = ResourceKey.create(
                Registries.LEVEL_STEM,
                Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "void_arena")
        );
        var stems = server.registryAccess().lookupOrThrow(Registries.LEVEL_STEM);
        helper.assertTrue(stems.containsKey(stemKey),
                "The data-driven LevelStem must be registered. Available stems: " + stems.keySet() + "; dimension types: " + server.registryAccess().lookupOrThrow(Registries.DIMENSION_TYPE).keySet() + "; normal preset dimensions: " + server.registryAccess().lookupOrThrow(Registries.WORLD_PRESET).getValue(ResourceKey.create(Registries.WORLD_PRESET, Identifier.fromNamespaceAndPath("minecraft", "normal"))).dimensions().keySet() + "; selected data packs: " + server.getPackRepository().getSelectedIds());

        ServerLevel arena = server.getLevel(VoidArenaDimensions.VOID_ARENA);
        helper.assertTrue(arena != null,
                "LevelStem is registered but its ServerLevel is not loaded. Loaded levels: " + server.levelKeys());
        helper.assertTrue(arena.dimension().equals(VoidArenaDimensions.VOID_ARENA),
                "The loaded level must use the exact Void Arena ResourceKey");
        helper.succeed();
    }

    @GameTest
    public void circularSanctumFallbackBuildsExpectedSymmetricGeometry(GameTestHelper helper) {
        ServerLevel arena = getArena(helper);
        VoidArenaService.ensureArenaGenerated(arena);

        boolean customTemplateExists = arena.getServer()
                .getStructureTemplateManager()
                .get(ARENA_TEMPLATE_ID)
                .isPresent();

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
        helper.assertTrue(arena.getBlockState(new BlockPos(6, 64, 0))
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
        ServerLevel arena = getArena(helper);
        VoidArenaService.ensureArenaGenerated(arena);

        VoidArenaSavedData savedData = VoidArenaSavedData.get(arena);
        helper.assertTrue(savedData.isArenaGenerated(),
                "SavedData must mark the arena as generated after the first generation pass");

        boolean secondPassGenerated = VoidArenaService.ensureArenaGenerated(arena);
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

    private static ServerLevel getArena(GameTestHelper helper) {
        ServerLevel arena = helper.getLevel().getServer().getLevel(VoidArenaDimensions.VOID_ARENA);
        if (arena == null) {
            throw new AssertionError("arcanevault:void_arena is not registered or loaded");
        }
        return arena;
    }
}
