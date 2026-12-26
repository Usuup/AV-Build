package com.usuup.arcanevault;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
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
    public void dungeonArrivalPlatformProvidesSafeTwoBlockHeadroom(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos feet = helper.absolutePos(new BlockPos(10, 64, 10));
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
            StructureTemplate template = manager.get(Identifier.fromNamespaceAndPath(
                    ArcaneVault.MOD_ID, "dungeon/9x9x9/" + name)).orElse(null);
            helper.assertTrue(template != null, "Missing 9x9x9 Dungeon room template: " + name);
            helper.assertTrue(template.getSize().getX() == 9 && template.getSize().getY() == 9
                            && template.getSize().getZ() == 9,
                    "Unexpected dimensions for 9x9x9 Dungeon room: " + name);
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
                        + DungeonGenerator.largeRoomNamesForGameTest().size() == 16,
                "All 16 authored Dungeon NBT templates must remain registered.");
        helper.succeed();
    }

    @GameTest(maxTicks = 1200)
    public void dungeonGeneratorBuildsArrivalRoomAcrossMultipleTicks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(Level.NETHER);
        loadGroupChunks(level, 0, 0);
        DungeonSavedData state = DungeonSavedData.get(level);
        DungeonGenerator.GroupBuilder builder =
                DungeonGenerator.createGroupBuilder(level, 0, 0, state.sessionId());
        helper.assertTrue(state.cellStamp(0, 0) != state.sessionId(),
                "The arrival group must start without a current-session stamp.");
        builder.step();
        helper.assertTrue(state.cellStamp(0, 0) != state.sessionId()
                        && state.cellStamp(1, 1) != state.sessionId(),
                "Intermediate builder steps must not write cell session stamps.");
        runBuilder(helper, builder, () -> {
            helper.assertTrue(level.getBlockState(DungeonGenerator.GRID_ORIGIN).isSolidRender(),
                    "The generated arrival room must provide a solid floor.");
            for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) {
                helper.assertTrue(state.cellStamp(dx, dz) == state.sessionId(),
                        "All four cell stamps must be written after finalization.");
            }
            helper.succeed();
        });
    }

    @GameTest
    public void dungeonContainersReceiveRandomEnchantedBooks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos chestPos = helper.absolutePos(new BlockPos(5, 1, 5));
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
        helper.assertTrue(level.getBlockEntity(chestPos) instanceof Container,
                "A placed chest must expose a Container block entity.");
        Container container = (Container) level.getBlockEntity(chestPos);
        int placed = DungeonGenerator.fillContainerForGameTest(level, container, level.getRandom());
        helper.assertTrue(placed > 0, "An empty Dungeon container must receive enchanted books.");
        boolean foundValidBook = false;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.is(Items.ENCHANTED_BOOK)
                    && !stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).isEmpty()) {
                foundValidBook = true;
                break;
            }
        }
        helper.assertTrue(foundValidBook, "Generated loot must contain a valid enchanted book.");
        helper.succeed();
    }

    @GameTest(maxTicks = 1200)
    public void unboundedDungeonGridSupportsNegativeAndFarCoordinates(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(Level.END);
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

    @GameTest
    public void neighboringDungeonCellsShareDoorMasksAtPositiveAndNegativeCoordinates(GameTestHelper helper) {
        long seed = 0x5A17C0DEL;
        for (int x = -20; x <= 20; x++) for (int z = -20; z <= 20; z++) {
            int current = DungeonGenerator.edgeMask(seed, x, z);
            int east = DungeonGenerator.edgeMask(seed, x + 1, z);
            int south = DungeonGenerator.edgeMask(seed, x, z + 1);
            helper.assertTrue(((current & 2) != 0) == ((east & 8) != 0),
                    "East/West door mismatch at cell " + x + "," + z);
            helper.assertTrue(((current & 4) != 0) == ((south & 1) != 0),
                    "South/North door mismatch at cell " + x + "," + z);
        }
        helper.succeed();
    }

    @GameTest
    public void dungeonSessionOccupancyTransitionResetsExactlyOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(DungeonDimensions.DUNGEON);
        DungeonSavedData state = DungeonSavedData.get(level);
        long before = state.sessionId();
        DungeonSessionService.reconcileOccupancyForGameTest(level, 2);
        helper.assertTrue(state.isSessionOccupied(), "A non-empty Dungeon player count marks the session occupied.");
        helper.assertTrue(state.sessionId() == before, "Entering occupancy must not reset the session.");
        DungeonSessionService.reconcileOccupancyForGameTest(level, 0);
        long afterReset = state.sessionId();
        helper.assertTrue(!state.isSessionOccupied(), "Zero Dungeon players must clear occupancy.");
        helper.assertTrue(afterReset == before + 1, "Occupied -> empty increments sessionId exactly once.");
        DungeonSessionService.reconcileOccupancyForGameTest(level, 0);
        DungeonSessionService.reconcileOccupancyForGameTest(level, 0);
        helper.assertTrue(state.sessionId() == afterReset, "Repeated empty ticks must not reset again.");
        helper.succeed();
    }

    @GameTest
    public void dungeonChunkLoadOnlyEnqueuesWithoutPlacingBlocks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(Level.NETHER);
        DungeonGenerationQueue.clearForGameTest(level);
        BlockPos marker = DungeonGenerator.GRID_ORIGIN.offset(100 * 9 - 4, 0, 100 * 9 - 4);
        level.setBlock(marker, Blocks.DIAMOND_BLOCK.defaultBlockState(), 3);
        LevelChunk chunk = level.getChunk(56, 56);
        DungeonGenerationQueue.enqueueCandidatesForChunk(level, chunk);
        helper.assertTrue(DungeonGenerationQueue.hasPendingForGameTest(level, 100, 100),
                "A Dungeon chunk-load callback must enqueue candidate group keys.");
        helper.assertTrue(level.getBlockState(marker).is(Blocks.DIAMOND_BLOCK),
                "Chunk-load enqueue must not synchronously place or clear any blocks.");
        DungeonGenerationQueue.clearForGameTest(level);
        helper.succeed();
    }

    @GameTest
    public void dungeonQueueDeduplicatesGroupsAndFiltersSevenChunkRadius(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonGenerationQueue.clearForGameTest(level);
        DungeonGenerationQueue.enqueueForGameTest(level, 200, -400, false);
        DungeonGenerationQueue.enqueueForGameTest(level, 200, -400, false);
        DungeonGenerationQueue.enqueueForGameTest(level, 200, -400, true);
        helper.assertTrue(DungeonGenerationQueue.pendingCountForGameTest(level) == 1,
                "Repeated chunk/player discoveries must deduplicate the same packed group key.");
        helper.assertTrue(DungeonGenerationQueue.groupWithinPlayerRadiusForGameTest(12, 0, 0, 0),
                "A group whose complete chunk footprint is within seven chunks must be eligible.");
        helper.assertTrue(!DungeonGenerationQueue.groupWithinPlayerRadiusForGameTest(14, 0, 0, 0),
                "A group extending beyond the seven-chunk radius must be rejected.");
        DungeonGenerationQueue.clearForGameTest(level);
        helper.succeed();
    }

    @GameTest
    public void dungeonSessionResetCancelsStaleActiveAndQueuedWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(VoidArenaDimensions.VOID_ARENA);
        DungeonGenerationQueue.clearForGameTest(level);
        DungeonSavedData state = DungeonSavedData.get(level);
        state.stampCell(0, 0);
        state.stampCell(1, 0);
        state.stampCell(0, 1);
        state.stampCell(1, 1);
        DungeonGenerationQueue.enqueueForGameTest(level, 8, 8, false);
        DungeonGenerationQueue.startForGameTest(level, 8, 8);
        DungeonSessionService.reconcileOccupancyForGameTest(level, 1);
        long previous = state.sessionId();
        DungeonSessionService.reconcileOccupancyForGameTest(level, 0);
        helper.assertTrue(state.sessionId() == previous + 1, "Reset must advance the session ID.");
        helper.assertTrue(!DungeonGenerationQueue.isActiveForGameTest(level),
                "An active builder from the previous session must be cancelled.");
        helper.assertTrue(DungeonGenerationQueue.pendingCountForGameTest(level) == 1
                        && DungeonGenerationQueue.hasPendingForGameTest(level, 0, 0)
                        && !DungeonGenerationQueue.hasPendingForGameTest(level, 8, 8),
                "Reset must discard stale work and enqueue deduplicated tracked groups.");
        DungeonGenerationQueue.clearForGameTest(level);
        helper.succeed();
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
        long oldSession = state.sessionId();
        DungeonGenerator.GroupBuilder builder =
                DungeonGenerator.createGroupBuilder(level, groupX, groupZ, state.sessionId());
        runBuilder(helper, builder, () -> {
            helper.assertTrue(state.sessionId() == oldSession, "Clearing a group must not mutate the session ID.");
            helper.assertTrue(!level.getBlockState(oldChest).is(Blocks.CHEST)
                            && !level.getBlockState(oldChest.offset(0, 0, -1)).is(Blocks.BEDROCK),
                    "Old container blocks and player-placed blocks must be cleared at the runtime GRID_ORIGIN offset.");
            helper.succeed();
        });
    }


    @GameTest
    public void dungeonQueueSkipsGroupsAlreadyStampedForCurrentSession(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().getLevel(Level.END);
        DungeonGenerationQueue.clearForGameTest(level);
        DungeonSavedData state = DungeonSavedData.get(level);
        state.stampCell(4, 6);
        state.stampCell(5, 6);
        state.stampCell(4, 7);
        state.stampCell(5, 7);
        DungeonGenerationQueue.enqueueForGameTest(level, 4, 6, false);
        helper.assertTrue(DungeonGenerationQueue.pendingCountForGameTest(level) == 0,
                "A current-session group must not be regenerated or refill its loot on repeated discovery.");
        DungeonGenerationQueue.clearForGameTest(level);
        helper.succeed();
    }

    private static void loadGroupChunks(ServerLevel level, int anchorX, int anchorZ) {
        BlockPos origin = DungeonGenerator.GRID_ORIGIN.offset(anchorX * 9 - 4, 0, anchorZ * 9 - 4);
        int maxX = origin.getX() + 17;
        int maxZ = origin.getZ() + 17;
        for (int cx = Math.floorDiv(origin.getX(), 16); cx <= Math.floorDiv(maxX, 16); cx++)
            for (int cz = Math.floorDiv(origin.getZ(), 16); cz <= Math.floorDiv(maxZ, 16); cz++) level.getChunk(cx, cz);
    }

    private static void runBuilder(GameTestHelper helper, DungeonGenerator.GroupBuilder builder, Runnable completed) {
        helper.runAfterDelay(1, () -> {
            boolean done = builder.step();
            if (done) completed.run();
            else if (builder.isAborted()) helper.fail("Dungeon group builder aborted before finalization.");
            else runBuilder(helper, builder, completed);
        });
    }
}