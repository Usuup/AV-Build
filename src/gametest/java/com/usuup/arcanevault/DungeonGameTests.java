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
}
