package com.usuup.arcanevault;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.gametest.framework.GameTestHelper;

public final class ToolTalentsGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void toolAcquisitionPermanentlyUnlocksEachTalent(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.getInventory().setItem(0, new ItemStack(Items.IRON_AXE));
        player.getInventory().setItem(1, new ItemStack(Items.IRON_HOE));
        player.getInventory().setItem(2, new ItemStack(Items.IRON_PICKAXE));
        ToolTalentsService.unlockTalentsFromInventory(player);
        for (String node : List.of("timber", "harvester", "veinminer")) {
            var holder = h.getLevel().getServer().getAdvancements().get(
                    Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/skill/utility/" + node));
            h.assertTrue(holder != null && player.getAdvancements().getOrStartProgress(holder).isDone(),
                    node + " must permanently unlock after the matching tool enters inventory");
        }
        h.succeed();
    }

    @GameTest
    public void timberLeavesCannotBridgeSeparateTrunks(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos origin = h.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(origin, Blocks.OAK_LOG.defaultBlockState(), 3);
        level.setBlock(origin.east(), Blocks.OAK_LOG.defaultBlockState(), 3);
        level.setBlock(origin.east(2), Blocks.OAK_LEAVES.defaultBlockState(), 3);
        level.setBlock(origin.east(3), Blocks.BIRCH_LOG.defaultBlockState(), 3);
        int connected = ToolTalentsService.scanTreeCountForGameTest(level, origin);
        h.assertTrue(connected == 2,
                "Timber must include the adjacent trunk and foliage but must not cross foliage into a second trunk; found " + connected);
        h.assertTrue(ToolTalentsService.timberBlockConsumesDurabilityForGameTest(Blocks.OAK_LOG.defaultBlockState())
                && !ToolTalentsService.timberBlockConsumesDurabilityForGameTest(Blocks.OAK_LEAVES.defaultBlockState()),
                "Timber logs consume durability, while foliage does not");
        h.succeed();
    }

    @GameTest
    public void veinminerMatchesOnlySameOreBlockAcrossDiagonalConnections(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos origin = h.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(origin, Blocks.IRON_ORE.defaultBlockState(), 3);
        level.setBlock(origin.offset(1, 1, 1), Blocks.IRON_ORE.defaultBlockState(), 3);
        level.setBlock(origin.offset(2, 2, 2), Blocks.IRON_ORE.defaultBlockState(), 3);
        level.setBlock(origin.offset(3, 2, 2), Blocks.GOLD_ORE.defaultBlockState(), 3);
        int connected = ToolTalentsService.scanOreCountForGameTest(level, origin, Blocks.IRON_ORE);
        h.assertTrue(connected == 2, "Veinminer must scan diagonal neighbors but exclude different ore IDs");
        h.succeed();
    }

    @GameTest
    public void veinminerSilkTouchAndFortuneUseVanillaLootAndXp(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
        BlockState ore = Blocks.DIAMOND_ORE.defaultBlockState();
        level.setBlock(pos, ore, 3);
        var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        ItemStack silkTool = new ItemStack(Items.DIAMOND_PICKAXE);
        ItemEnchantments.Mutable silk = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        silk.set(enchantments.getOrThrow(Enchantments.SILK_TOUCH), 1);
        silkTool.set(DataComponents.ENCHANTMENTS, silk.toImmutable());
        List<ItemStack> silkDrops = Block.getDrops(ore, level, pos, level.getBlockEntity(pos), player, silkTool);
        h.assertTrue(silkDrops.stream().anyMatch(stack -> stack.is(Items.DIAMOND_ORE)),
                "Silk Touch must preserve the ore block through vanilla loot tables");
        ore.spawnAfterBreak(level, pos, silkTool, true);
        h.assertTrue(level.getEntitiesOfClass(ExperienceOrb.class, new AABB(pos).inflate(2.0D)).isEmpty(),
                "Silk Touch must not produce ore XP");

        ItemStack fortuneTool = new ItemStack(Items.DIAMOND_PICKAXE);
        ItemEnchantments.Mutable fortune = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        fortune.set(enchantments.getOrThrow(Enchantments.FORTUNE), 3);
        fortuneTool.set(DataComponents.ENCHANTMENTS, fortune.toImmutable());
        List<ItemStack> fortuneDrops = Block.getDrops(ore, level, pos, level.getBlockEntity(pos), player, fortuneTool);
        h.assertTrue(fortuneDrops.stream().anyMatch(stack -> stack.is(Items.DIAMOND)),
                "Fortune must use vanilla loot calculations and produce the ore's normal resource drop");
        h.succeed();
    }

    @GameTest
    public void harvesterReplantsOnlyWhenMatchingSeedExists(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
        BlockState mature = Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7);
        level.setBlock(pos.below(), Blocks.FARMLAND.defaultBlockState(), 3);
        level.setBlock(pos, mature, 3);
        h.assertTrue(mature.canSurvive(level, pos), "Test wheat must have valid farmland below it");
        ArrayList<ItemStack> withSeed = new ArrayList<>();
        withSeed.add(new ItemStack(Items.WHEAT_SEEDS, 1));
        h.assertTrue(ToolTalentsService.applyCropReplant(level, pos, mature, withSeed),
                "A harvested crop must be replanted when its loot contains a matching seed");
        h.assertTrue(level.getBlockState(pos).getValue(CropBlock.AGE) == 0,
                "Replanted wheat must return to age zero");

        level.setBlock(pos, mature, 3);
        h.assertTrue(!ToolTalentsService.applyCropReplant(level, pos, mature, new ArrayList<>()),
                "A crop without a matching seed must not be replanted");
        h.assertTrue(level.getBlockState(pos).isAir(), "Crop without a seed must be removed");
        h.succeed();
    }

    @GameTest
    public void veinminerQueueProcessesConnectedOreAcrossServerTicks(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_PICKAXE));
        ItemStack tool = player.getMainHandItem();
        BlockPos origin = h.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(origin, Blocks.IRON_ORE.defaultBlockState(), 3);
        level.setBlock(origin.east(), Blocks.IRON_ORE.defaultBlockState(), 3);
        level.setBlock(origin.east(2), Blocks.IRON_ORE.defaultBlockState(), 3);
        level.setBlock(origin.east(3), Blocks.IRON_ORE.defaultBlockState(), 3);
        ToolTalentsService.enqueueTestJob(player, level, origin, tool, 3);

        ToolTalentsService.processJobForGameTest(player, 1);
        h.assertTrue(level.getBlockState(origin.east()).isAir()
                && ToolTalentsService.queuedBlocksForGameTest(player) == 2,
                "The first server-tick budget must process one ore and preserve the remaining queue");
        ToolTalentsService.processJobForGameTest(player, 1);
        h.assertTrue(level.getBlockState(origin.east(2)).isAir()
                && ToolTalentsService.queuedBlocksForGameTest(player) == 1,
                "The next server tick must continue the same connected ore queue");
        ToolTalentsService.processJobForGameTest(player, 1);
        h.assertTrue(level.getBlockState(origin.east(3)).isAir()
                && ToolTalentsService.queuedBlocksForGameTest(player) == 0,
                "The final server tick must finish the queue without a total-block cap");
        h.succeed();
    }

    @GameTest
    public void brokenToolStopsTheRemainingQueue(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_PICKAXE));
        ItemStack tool = player.getMainHandItem();
        tool.setDamageValue(tool.getMaxDamage());
        BlockPos origin = h.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(origin.east(), Blocks.IRON_ORE.defaultBlockState(), 3);
        level.setBlock(origin.east(2), Blocks.IRON_ORE.defaultBlockState(), 3);
        ToolTalentsService.enqueueTestJob(player, level, origin, tool, 2);
        ToolTalentsService.processJobForGameTest(player, 2);
        h.assertTrue(!ToolTalentsService.canContinueAfterToolDamage(player.getMainHandItem()),
                "A tool at maximum damage must be treated as broken");
        h.assertTrue(!level.getBlockState(origin.east()).isAir()
                && !level.getBlockState(origin.east(2)).isAir()
                && ToolTalentsService.queuedBlocksForGameTest(player) == 0,
                "A broken tool must clear the remaining queue without mining another block");
        h.succeed();
    }

    @GameTest
    public void playerQueuesAreIsolatedAndToolBreakStopsFurtherWork(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer first = h.makeMockServerPlayerInLevel();
        ServerPlayer second = h.makeMockServerPlayerInLevel();
        ItemStack firstTool = new ItemStack(Items.IRON_PICKAXE);
        ItemStack secondTool = new ItemStack(Items.IRON_PICKAXE);
        first.setItemSlot(EquipmentSlot.MAINHAND, firstTool);
        second.setItemSlot(EquipmentSlot.MAINHAND, secondTool);
        BlockPos origin = h.absolutePos(new BlockPos(1, 1, 1));
        ToolTalentsService.enqueueTestJob(first, level, origin, firstTool, 3);
        ToolTalentsService.enqueueTestJob(second, level, origin, secondTool, 5);
        h.assertTrue(ToolTalentsService.queuedBlocksForGameTest(first) == 3
                && ToolTalentsService.queuedBlocksForGameTest(second) == 5,
                "A player's queued blocks must not be merged with another player's queue");

        ItemStack fragile = new ItemStack(Items.WOODEN_PICKAXE);
        fragile.setDamageValue(fragile.getMaxDamage());
        h.assertTrue(!ToolTalentsService.canContinueAfterToolDamage(fragile),
                "A broken tool must stop queued block processing");
        ToolTalentsService.clearJobForGameTest(first);
        ToolTalentsService.clearJobForGameTest(second);
        h.succeed();
    }


    @GameTest
    public void curePlagueTracksOwnedSwordWhileGoldenAppleIsInMainHand(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));

        UUID swordId = OathboundService.initializeOathboundForAdmin(player);
        h.assertTrue(swordId != null, "The test player must receive a registered Oathbound Sword");
        ItemStack oathboundSword = player.getMainHandItem().copy();

        // Curing requires the Golden Apple in hand; the Oathbound Sword remains in inventory.
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_APPLE));
        player.getInventory().setItem(1, oathboundSword);
        ZombieVillager zombie = EntityTypes.ZOMBIE_VILLAGER.create(level, EntitySpawnReason.EVENT);
        h.assertTrue(zombie != null, "The test must create a Zombie Villager");

        OathboundQuestService.recordCureStart(zombie, player);
        OathboundSavedData data = OathboundSavedData.get(level.getServer());
        OathboundSavedData.CureContext context = data.getCureContext(zombie.getUUID());
        h.assertTrue(context != null && context.weaponUuid().equals(swordId.toString())
                        && context.playerUuid().equals(player.getUUID().toString()),
                "Cure start must capture the player's owned sword from inventory, not require it in main hand");

        OathboundQuestService.completeCure(level.getServer(), zombie.getUUID());
        h.assertTrue(data.getQuestProgress(swordId).aCureForThePlague() == 1,
                "A successful cure must increment the matching Oathbound Sword's Cure Plague progress");
        h.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
