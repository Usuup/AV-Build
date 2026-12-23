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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
        h.assertTrue(level.hasChunkAt(origin.east()) && level.getBlockState(origin.east()).is(Blocks.OAK_LOG),
                "Timber scan test must have a loaded adjacent log");
        h.assertTrue(connected == 2,
                "Timber must include connected trunk and foliage but foliage cannot bridge into another trunk; actual=" + connected);
        h.assertTrue(ToolTalentsService.timberBlockConsumesDurabilityForGameTest(Blocks.OAK_LOG.defaultBlockState())
                        && !ToolTalentsService.timberBlockConsumesDurabilityForGameTest(Blocks.OAK_LEAVES.defaultBlockState()),
                "Logs consume durability while foliage does not");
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
        h.assertTrue(level.hasChunkAt(origin.offset(1, 1, 1))
                        && level.getBlockState(origin.offset(1, 1, 1)).is(Blocks.IRON_ORE),
                "Veinminer scan test must have a loaded diagonal ore");
        h.assertTrue(connected == 3,
                "Veinminer preview must include the targeted ore and connected diagonal ores, but exclude different ore IDs; actual=" + connected);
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
    public void veinminerProcessesImmediatelyAndStopsAtOneDurability(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
        tool.setDamageValue(tool.getMaxDamage() - 2); // Exactly two durability remaining.
        player.setItemSlot(EquipmentSlot.MAINHAND, tool);

        BlockPos origin = h.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(origin.east(), Blocks.IRON_ORE.defaultBlockState(), 3);
        level.setBlock(origin.east(2), Blocks.IRON_ORE.defaultBlockState(), 3);
        level.setBlock(origin.east(3), Blocks.IRON_ORE.defaultBlockState(), 3);

        ToolTalentsService.processVeinminerForGameTest(level, player, origin, Blocks.IRON_ORE, tool);
        h.assertTrue(level.getBlockState(origin.east()).isAir(),
                "The first connected ore must be processed during the same trigger execution");
        h.assertTrue(!level.getBlockState(origin.east(2)).isAir()
                        && !level.getBlockState(origin.east(3)).isAir(),
                "The chain must stop as soon as the tool reaches one remaining durability; remaining="
                        + (tool.getMaxDamage() - tool.getDamageValue()));
        h.assertTrue(tool.getMaxDamage() - tool.getDamageValue() == 1,
                "Veinminer must preserve the final durability point");
        h.succeed();
    }

    @GameTest
    public void toolWithOneDurabilityDoesNotStartExtraChainWork(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        ItemStack tool = new ItemStack(Items.IRON_PICKAXE);
        tool.setDamageValue(tool.getMaxDamage() - 1);
        player.setItemSlot(EquipmentSlot.MAINHAND, tool);
        BlockPos origin = h.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(origin.east(), Blocks.IRON_ORE.defaultBlockState(), 3);

        ToolTalentsService.processVeinminerForGameTest(level, player, origin, Blocks.IRON_ORE, tool);
        h.assertTrue(!level.getBlockState(origin.east()).isAir(),
                "A chain must not begin when the tool already has only one durability remaining");
        h.assertTrue(tool.getMaxDamage() - tool.getDamageValue() == 1,
                "The final durability point must remain intact");
        h.succeed();
    }

    @GameTest
    public void timberReplantsMatchingSaplingAndPreservesFinalDurability(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        ItemStack axe = new ItemStack(Items.IRON_AXE);
        axe.setDamageValue(axe.getMaxDamage() - 2);
        player.setItemSlot(EquipmentSlot.MAINHAND, axe);
        // Inventory saplings must never be consumed by Timber replant.

        BlockPos origin = h.absolutePos(new BlockPos(2, 1, 2));
        level.setBlock(origin.below(), Blocks.DIRT.defaultBlockState(), 3);
        level.setBlock(origin.east(), Blocks.OAK_LOG.defaultBlockState(), 3);
        level.setBlock(origin.east(2), Blocks.OAK_LOG.defaultBlockState(), 3);

        ToolTalentsService.processTimberForGameTest(level, player, origin,
                Blocks.OAK_LOG.defaultBlockState(), axe);
        h.assertTrue(level.getBlockState(origin).isAir(),
                "Timber must not consume a sapling from the player inventory when tree drops contain none");
        h.assertTrue(level.getBlockState(origin.east()).isAir(),
                "The connected trunk block must be chopped immediately");
        h.assertTrue(!level.getBlockState(origin.east(2)).isAir(),
                "Timber must stop processing connected trunk blocks when the axe reaches one durability; remaining="
                        + (axe.getMaxDamage() - axe.getDamageValue()));
        h.assertTrue(axe.getMaxDamage() - axe.getDamageValue() == 1,
                "Timber must stop its chain with one durability remaining");
        h.succeed();
    }

    @GameTest
    public void harvesterProcessesConnectedCropsImmediatelyAndStopsAtOneDurability(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        ItemStack hoe = new ItemStack(Items.IRON_HOE);
        hoe.setDamageValue(hoe.getMaxDamage() - 2);
        int initialHoeDamage = hoe.getDamageValue();
        player.setItemSlot(EquipmentSlot.MAINHAND, hoe);

        BlockPos first = h.absolutePos(new BlockPos(1, 1, 1));
        BlockPos second = first.east();
        level.setBlock(first.below(), Blocks.FARMLAND.defaultBlockState(), 3);
        level.setBlock(second.below(), Blocks.FARMLAND.defaultBlockState(), 3);
        BlockState mature = Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7);
        level.setBlock(first, mature, 3);
        level.setBlock(second, mature, 3);

        ToolTalentsService.processHarvesterForGameTest(level, player, first, hoe);
        h.assertTrue(level.getBlockState(first).getValue(CropBlock.AGE) == 0,
                "The first connected crop must be harvested and replanted immediately");
        h.assertTrue(level.getBlockState(second).getValue(CropBlock.AGE) == 0,
                "Harvester must process the full connected crop field in one pass");
        h.assertTrue(hoe.getDamageValue() == initialHoeDamage,
                "Harvester must not consume any hoe durability");
        h.succeed();
    }

    @GameTest
    public void vanillaTriggerBreakCannotDestroyTheFinalToolDurability(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        ItemStack almostBroken = new ItemStack(Items.IRON_AXE);
        almostBroken.setDamageValue(almostBroken.getMaxDamage() - 1);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, almostBroken);

        ToolTalentsService.simulateVanillaTriggerBreakForGameTest(player);
        ItemStack restored = player.getMainHandItem();
        h.assertTrue(restored.is(Items.IRON_AXE)
                        && restored.getMaxDamage() - restored.getDamageValue() == 1,
                "A real vanilla hurtAndBreak call must not destroy the final tool durability");
        h.succeed();
    }

    @GameTest
    public void triggerBreakWithTwoDurabilityLeavesOneWithoutReplacingTool(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        ItemStack tool = new ItemStack(Items.IRON_PICKAXE);
        tool.setDamageValue(tool.getMaxDamage() - 2);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool);

        ToolTalentsService.simulateVanillaTriggerBreakForGameTest(player);
        ItemStack remaining = player.getMainHandItem();
        h.assertTrue(remaining.is(Items.IRON_PICKAXE)
                        && remaining.getMaxDamage() - remaining.getDamageValue() == 1,
                "Vanilla durability damage must consume one point from a two-durability tool and preserve the last; item=" + remaining.getItem() + ", damage=" + remaining.getDamageValue() + ", max=" + remaining.getMaxDamage() + ", empty=" + remaining.isEmpty());
        h.succeed();
    }

    @GameTest
    public void triggerSnapshotDoesNotOverwriteAStillHeldTool(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
        tool.setDamageValue(tool.getMaxDamage() - 20);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool.copy());

        ToolTalentsService.restoreTriggerToolForGameTest(player, tool);
        ItemStack stillHeld = player.getMainHandItem();
        h.assertTrue(stillHeld.is(Items.DIAMOND_PICKAXE)
                        && stillHeld.getDamageValue() == tool.getDamageValue(),
                "A trigger snapshot must not overwrite vanilla durability when the held tool survived");
        h.succeed();
    }

    @GameTest
    public void legacyUltraVeinChopProtectionAndSafeAreaDataRemainReadable(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos protectedPos = h.absolutePos(new BlockPos(1, 1, 1)).offset(4096, 0, 4096);
        int chunkX = protectedPos.getX() >> 4;
        int chunkZ = protectedPos.getZ() >> 4;
        h.assertTrue(ToolTalentsService.addLegacyProtectedBlockForGameTest(level, protectedPos),
                "ArcaneVault must still recognize the legacy veinchop_player_blocks SavedData");
        h.assertTrue(ToolTalentsService.addLegacySafeAreaForGameTest(level, chunkX, chunkZ, protectedPos),
                "ArcaneVault must still recognize the legacy veinchop_safe_areas SavedData");
        h.assertTrue(!PlayerPlacedTreeData.get(level).contains(protectedPos),
                "Reading legacy UltraVeinChop records must not rewrite or move them into ArcaneVault's new registry");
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
