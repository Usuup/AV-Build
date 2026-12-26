package com.usuup.arcanevault;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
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

    @GameTest
    public void dungeonGeneratorPlacesSafeArrivalRoom(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos floor = helper.absolutePos(new BlockPos(8, 1, 8));
        helper.assertTrue(DungeonGenerator.generateForGameTest(level, floor),
                "The Dungeon generator must place the guaranteed normal arrival room.");
        helper.assertTrue(level.getBlockState(floor).isSolidRender(),
                "The arrival room must provide a solid floor at its center.");
        helper.succeed();
    }

    @GameTest
    public void dungeonContainersReceiveRandomEnchantedBooks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos chestPos = helper.absolutePos(new BlockPos(5, 1, 5));
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
        helper.assertTrue(level.getBlockEntity(chestPos) instanceof Container,
                "A placed chest must expose a Container block entity.");

        int placed = DungeonGenerator.fillContainerForGameTest(level, chestPos, level.getRandom());
        Container container = (Container) level.getBlockEntity(chestPos);
        helper.assertTrue(placed > 0, "An empty Dungeon container must receive at least one enchanted book.");

        boolean foundValidBook = false;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.is(Items.ENCHANTED_BOOK)
                    && !stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).isEmpty()) {
                foundValidBook = true;
                break;
            }
        }
        helper.assertTrue(foundValidBook,
                "Generated loot must be an enchanted book with a stored vanilla or ArcaneVault enchantment.");
        helper.succeed();
    }

    @GameTest
    public void unboundedDungeonGridSupportsNegativeAndFarCoordinates(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int cellX = 7, cellZ = -9;
        helper.assertTrue(DungeonGenerator.ensureCellForGameTest(level, cellX, cellZ),
                "A cell beyond the former radius-two boundary must generate.");
        DungeonSavedData state = DungeonSavedData.get(level);
        int anchorX = Math.floorDiv(cellX, 2) * 2;
        int anchorZ = Math.floorDiv(cellZ, 2) * 2;
        helper.assertTrue(state.cellStamp(anchorX, anchorZ) == state.sessionId()
                        && state.cellStamp(anchorX + 1, anchorZ + 1) == state.sessionId(),
                "All four cells in a deterministic macro group must receive the active session stamp.");
        helper.succeed();
    }

    @GameTest
    public void neighboringDungeonCellsShareDoorMasksAtPositiveAndNegativeCoordinates(GameTestHelper helper) {
        long seed = 0x5A17C0DEL;
        for (int x = -20; x <= 20; x++) {
            for (int z = -20; z <= 20; z++) {
                int current = DungeonGenerator.edgeMask(seed, x, z);
                int east = DungeonGenerator.edgeMask(seed, x + 1, z);
                int south = DungeonGenerator.edgeMask(seed, x, z + 1);
                helper.assertTrue(((current & 2) != 0) == ((east & 8) != 0),
                        "East/West door mismatch at cell " + x + "," + z);
                helper.assertTrue(((current & 4) != 0) == ((south & 1) != 0),
                        "South/North door mismatch at cell " + x + "," + z);
            }
        }
        helper.succeed();
    }

    @GameTest
    public void dungeonExitLifecycleIsIdempotentAcrossLogoutDimensionChangeAndRespawn(GameTestHelper helper) {
        DungeonSavedData state = DungeonSavedData.get(helper.getLevel());
        java.util.UUID first = java.util.UUID.randomUUID();
        java.util.UUID second = java.util.UUID.randomUUID();
        long before = state.sessionId();
        DungeonSessionService.addPlayerForGameTest(state, first);
        DungeonSessionService.addPlayerForGameTest(state, second);
        helper.assertTrue(!DungeonSessionService.removePlayerForGameTest(state, first),
                "Removing one of multiple players must not reset the session.");
        helper.assertTrue(state.sessionId() == before, "Session ID changed while a player remained.");
        helper.assertTrue(DungeonSessionService.removePlayerForGameTest(state, second),
                "The final player exit must trigger exactly one reset.");
        long afterReset = state.sessionId();
        helper.assertTrue(afterReset == before + 1, "The last-player transition must increment sessionId once.");
        helper.assertTrue(!DungeonSessionService.removePlayerForGameTest(state, second)
                        && !DungeonSessionService.removePlayerForGameTest(state, first),
                "Repeated logout/dimension-change/respawn callbacks must be idempotent.");
        helper.assertTrue(state.sessionId() == afterReset,
                "Duplicate exit callbacks must not increment sessionId again.");
        helper.succeed();
    }

    @GameTest
    public void dungeonSessionRegenerationClearsOldBlocksContainersAndDoesNotRefillTwice(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DungeonSavedData state = DungeonSavedData.get(level);
        helper.assertTrue(DungeonGenerator.generateForGameTest(level, new BlockPos(8, 1, 8)),
                "Initial session room group must generate.");
        BlockPos origin = new BlockPos(8, 1, 8).offset(-4, 0, -4);
        BlockPos oldChest = origin.offset(17, 8, 17);
        level.setBlock(oldChest, Blocks.CHEST.defaultBlockState(), 3);
        Container oldContainer = (Container) level.getBlockEntity(oldChest);
        oldContainer.setItem(0, new ItemStack(Items.DIAMOND, 3));
        oldContainer.setChanged();
        level.setBlock(oldChest.offset(0, 0, -1), Blocks.BEDROCK.defaultBlockState(), 3);

        java.util.UUID player = java.util.UUID.randomUUID();
        state.addActivePlayer(player);
        long oldSession = state.sessionId();
        helper.assertTrue(state.removeActivePlayerAndResetIfLast(player),
                "Removing the last player must rotate the dungeon session.");
        helper.assertTrue(state.sessionId() == oldSession + 1, "Session ID did not advance.");
        helper.assertTrue(DungeonGenerator.generateForGameTest(level, new BlockPos(8, 1, 8)),
                "The new session must regenerate the room group.");
        helper.assertTrue(!level.getBlockState(oldChest).is(Blocks.CHEST)
                        && !level.getBlockState(oldChest.offset(0, 0, -1)).is(Blocks.BEDROCK),
                "Old container blocks and player-placed blocks must be cleared on regeneration.");

        BlockPos testChest = origin.offset(17, 8, 17);
        level.setBlock(testChest, Blocks.CHEST.defaultBlockState(), 3);
        helper.assertTrue(DungeonGenerator.fillContainerForGameTest(level, testChest, level.getRandom()) > 0,
                "The regenerated session must be able to populate a fresh container with enchanted books.");
        int itemCount = DungeonGenerator.countContainerItemsForGameTest(level, testChest, 1, 1);
        helper.assertTrue(DungeonGenerator.generateForGameTest(level, new BlockPos(8, 1, 8)),
                "Re-accessing a current-session cell must succeed.");
        helper.assertTrue(DungeonGenerator.countContainerItemsForGameTest(level, testChest, 1, 1) == itemCount,
                "A cell already stamped for this session must not refill its containers.");
        helper.succeed();
    }
}
