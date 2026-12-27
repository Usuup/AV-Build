package com.usuup.arcanevault;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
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
import net.minecraft.server.level.ClientInformation;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.gametest.framework.GameTestHelper;

public final class ToolTalentsGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void toolAcquisitionAloneDoesNotUnlockUtilityTalents(GameTestHelper h) {
        ServerPlayer player = createSurvivalServerPlayer(h);
        player.getInventory().setItem(0, new ItemStack(Items.IRON_AXE));
        player.getInventory().setItem(1, new ItemStack(Items.IRON_HOE));
        player.getInventory().setItem(2, new ItemStack(Items.IRON_PICKAXE));
        ToolTalentsService.unlockTalentsFromInventory(player);
        for (String node : List.of("timber", "harvester", "veinminer", "smart_mine_selector", "broadwork")) {
            var holder = h.getLevel().getServer().getAdvancements().get(
                    Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/skill/utility/" + node));
            h.assertTrue(holder != null && !player.getAdvancements().getOrStartProgress(holder).isDone(),
                    node + " must remain locked until its separate advancement criteria are complete");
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


    @GameTest
    public void realGameModeBreakProtectsAxeAndPickaxeAtOneTwoAndThreeDurability(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ToolTalentsService.register();

        for (int modeIndex = 0; modeIndex < 2; modeIndex++) {
            boolean timber = modeIndex == 0;
            for (int scenario = 0; scenario < 3; scenario++) {
                int remainingBeforeTrigger = scenario + 1;
                ServerPlayer player = createSurvivalServerPlayer(h);
                player.setShiftKeyDown(true);
                ItemStack tool = new ItemStack(timber ? Items.IRON_AXE : Items.IRON_PICKAXE);
                tool.setDamageValue(tool.getMaxDamage() - remainingBeforeTrigger);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool);
                unlockToolTalent(level, player, timber ? "timber" : "veinminer");

                BlockPos trigger = h.absolutePos(new BlockPos(1 + scenario * 5, 1, timber ? 1 : 7));
                BlockPos firstChainBlock = trigger.above();
                BlockPos secondChainBlock = trigger.above(2);
                BlockState triggerState = timber
                        ? Blocks.OAK_LOG.defaultBlockState()
                        : Blocks.IRON_ORE.defaultBlockState();
                level.setBlock(trigger, triggerState, 3);
                level.setBlock(firstChainBlock, triggerState, 3);
                level.setBlock(secondChainBlock, triggerState, 3);

                boolean triggerBroken = destroyBlockThroughGameMode(player, trigger);
                ItemStack held = player.getMainHandItem();
                String modeName = timber ? "Timber/Axe" : "Veinminer/Pickaxe";
                h.assertTrue(!held.isEmpty() && held.is(timber ? Items.IRON_AXE : Items.IRON_PICKAXE),
                        modeName + " must never lose its tool at starting durability " + remainingBeforeTrigger);
                h.assertTrue(held.getMaxDamage() - held.getDamageValue() == 1,
                        modeName + " must finish with exactly one durability remaining");

                if (remainingBeforeTrigger == 1) {
                    h.assertTrue(!triggerBroken && !level.getBlockState(trigger).isAir(),
                            modeName + " must cancel the trigger break at one remaining durability");
                    h.assertTrue(!level.getBlockState(firstChainBlock).isAir(),
                            modeName + " must not start chain work when the trigger is canceled");
                } else {
                    h.assertTrue(triggerBroken && level.getBlockState(trigger).isAir(),
                            modeName + " must allow the real ServerPlayerGameMode trigger break");
                    h.assertTrue(level.getBlockState(firstChainBlock).isAir()
                                    == (remainingBeforeTrigger == 3),
                            modeName + " must process a chained block only when the trigger leaves more than one durability");
                    h.assertTrue(!level.getBlockState(secondChainBlock).isAir(),
                            modeName + " must stop before consuming the final durability point");
                }
            }
        }
        h.succeed();
    }

    @GameTest
    public void realGameModeBreakKeepsUnbreakingAndPenchantProgressForBothModes(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        var efficiency = enchantments.getOrThrow(Enchantments.EFFICIENCY);
        var unbreakingHolder = enchantments.getOrThrow(Enchantments.UNBREAKING);

        for (int modeIndex = 0; modeIndex < 2; modeIndex++) {
            boolean timber = modeIndex == 0;
            ServerPlayer player = createSurvivalServerPlayer(h);
            player.setShiftKeyDown(true);
            ItemStack tool = new ItemStack(timber ? Items.DIAMOND_AXE : Items.DIAMOND_PICKAXE);
            tool.setDamageValue(tool.getMaxDamage() - 20);
            int initialDamage = tool.getDamageValue();
            ItemEnchantments.Mutable enchantmentsOnTool = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
            enchantmentsOnTool.set(efficiency, 1);
            enchantmentsOnTool.set(unbreakingHolder, 3);
            tool.set(DataComponents.ENCHANTMENTS, enchantmentsOnTool.toImmutable());
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool);
            unlockToolTalent(level, player, timber ? "timber" : "veinminer");

            BlockPos trigger = h.absolutePos(new BlockPos(2 + modeIndex * 6, 1, 12));
            BlockState state = timber ? Blocks.OAK_LOG.defaultBlockState() : Blocks.IRON_ORE.defaultBlockState();
            level.setBlock(trigger, state, 3);
            for (int chainIndex = 1; chainIndex <= 12; chainIndex++) {
                level.setBlock(trigger.above(chainIndex), state, 3);
            }

            h.assertTrue(destroyBlockThroughGameMode(player, trigger),
                    "The real ServerPlayerGameMode path must break the " + (timber ? "Timber" : "Veinminer") + " trigger");
            ItemStack held = player.getMainHandItem();
            h.assertTrue(level.getBlockState(trigger.above(12)).isAir(),
                    "All twelve connected chain blocks must use the shared durability pipeline");
            h.assertTrue(held.is(timber ? Items.DIAMOND_AXE : Items.DIAMOND_PICKAXE)
                            && held.getDamageValue() - initialDamage < 13,
                    "Unbreaking III must reduce the total damage from thirteen normal block-break events; item="
                            + held.getItem() + ", initialDamage=" + initialDamage
                            + ", finalDamage=" + held.getDamageValue());
            int progress = readPenchantProgress(held, efficiency);
            h.assertTrue(progress == 13,
                    "Penchant must retain one progress increment for each of thirteen normal damage events; actual=" + progress);
        }
        h.succeed();
    }

    @GameTest
    public void durabilityModifierAboveOneRestoresToolAndRetainsPenchantProgress(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        var efficiency = enchantments.getOrThrow(Enchantments.EFFICIENCY);

        for (int modeIndex = 0; modeIndex < 2; modeIndex++) {
            boolean timber = modeIndex == 0;
            ServerPlayer player = createSurvivalServerPlayer(h);
            player.setShiftKeyDown(true);
            ItemStack tool = new ItemStack(timber ? Items.IRON_AXE : Items.IRON_PICKAXE);
            tool.setDamageValue(tool.getMaxDamage() - 3);
            ItemEnchantments.Mutable enchanted = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
            enchanted.set(efficiency, 1);
            tool.set(DataComponents.ENCHANTMENTS, enchanted.toImmutable());
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool);
            unlockToolTalent(level, player, timber ? "timber" : "veinminer");

            BlockPos trigger = h.absolutePos(new BlockPos(2 + modeIndex * 6, 1, 4));
            BlockState state = timber ? Blocks.OAK_LOG.defaultBlockState() : Blocks.IRON_ORE.defaultBlockState();
            BlockPos first = trigger.above();
            BlockPos second = trigger.above(2);
            level.setBlock(trigger, state, 3);
            level.setBlock(first, state, 3);
            level.setBlock(second, state, 3);

            boolean triggerBroken;
            ToolTalentsService.setChainDamagePerBlockForGameTest(2);
            try {
                triggerBroken = destroyBlockThroughGameMode(player, trigger);
            } finally {
                ToolTalentsService.clearChainDamagePerBlockForGameTest();
            }
            h.assertTrue(triggerBroken,
                    "The real ServerPlayerGameMode trigger must break before the modified chain cost is applied");

            ItemStack restored = player.getMainHandItem();
            h.assertTrue(restored.is(timber ? Items.IRON_AXE : Items.IRON_PICKAXE)
                            && restored.getMaxDamage() - restored.getDamageValue() == 1,
                    "A two-durability chain hit must restore the same tool at one remaining durability");
            h.assertTrue(level.getBlockState(first).isAir() && !level.getBlockState(second).isAir(),
                    "The modifier must process one block, restore safely, and stop the chain");
            int progress = readPenchantProgress(restored, efficiency);
            h.assertTrue(progress == 2,
                    "The restored tool must retain Penchant progress from both normal hurtAndBreak calls; actual=" + progress);
        }
        h.succeed();
    }

    @GameTest
    public void sharedDurabilityHelperSupportsFutureBlockSelectors(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
        tool.setDamageValue(tool.getMaxDamage() - 2);
        player.setItemSlot(EquipmentSlot.MAINHAND, tool);

        h.assertTrue(BlockBreakingToolDurability.canContinueChain(player, tool),
                "A future selector must be able to query the shared active-tool guard");
        h.assertTrue(!BlockBreakingToolDurability.damageAfterBlock(level, player, tool, 2),
                "A future selector's two-point block cost must stop safely at the final durability");
        ItemStack restored = player.getMainHandItem();
        h.assertTrue(restored.is(Items.DIAMOND_PICKAXE)
                        && restored.getMaxDamage() - restored.getDamageValue() == 1,
                "The shared helper must restore a broken selector tool at one durability");
        h.assertTrue(!BlockBreakingToolDurability.canContinueChain(player, restored),
                "A future selector must stop immediately when only one durability remains");
        BlockBreakingToolDurability.finishJob(player);
        h.succeed();
    }


    @GameTest
    public void smartMineSelectorToggleDefaultsOffAndIsolatedByPlayerUuid(GameTestHelper h) {
        ServerPlayer first = h.makeMockServerPlayerInLevel();
        ServerPlayer second = h.makeMockServerPlayerInLevel();
        unlockToolTalent(h.getLevel(), first, "smart_mine_selector");
        unlockToolTalent(h.getLevel(), second, "smart_mine_selector");

        h.assertTrue(!SmartMineSelectorService.isEnabledForGameTest(first)
                        && !SmartMineSelectorService.isEnabledForGameTest(second),
                "SMS must default to OFF for every player UUID");
        SmartMineSelectorService.setEnabledForGameTest(first, true);
        h.assertTrue(SmartMineSelectorService.isEnabledForGameTest(first),
                "Enabling SMS for one player must update that player's UUID state");
        h.assertTrue(!SmartMineSelectorService.isEnabledForGameTest(second),
                "A second player's SMS toggle must remain OFF and isolated");
        SmartMineSelectorService.clearForGameTest(first);
        h.assertTrue(!SmartMineSelectorService.isEnabledForGameTest(first),
                "Clearing a disconnected player must remove its toggle state");
        h.succeed();
    }

    @GameTest
    public void smartMineSelectorTagContainsOnlyTheSevenApprovedBlocks(GameTestHelper h) {
        var tag = SmartMineSelectorService.SMART_MINE_SELECTOR_BLOCKS;
        for (Block block : List.of(Blocks.GRANITE, Blocks.DIORITE, Blocks.ANDESITE,
                Blocks.TUFF, Blocks.CALCITE, Blocks.GRAVEL, Blocks.CLAY)) {
            h.assertTrue(block.defaultBlockState().is(tag),
                    "The SMS data tag must include " + block);
        }
        for (Block block : List.of(Blocks.STONE, Blocks.DEEPSLATE, Blocks.SAND, Blocks.RED_SAND,
                Blocks.BASALT, Blocks.SMOOTH_BASALT, Blocks.BLACKSTONE, Blocks.SOUL_SAND,
                Blocks.SOUL_SOIL, Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.NETHERRACK,
                Blocks.MUD, Blocks.PODZOL, Blocks.MYCELIUM, Blocks.SNOW_BLOCK,
                Blocks.DRIPSTONE_BLOCK, Blocks.PRISMARINE, Blocks.IRON_ORE, Blocks.DIAMOND_ORE,
                Blocks.OAK_LOG, Blocks.POLISHED_GRANITE)) {
            h.assertTrue(!block.defaultBlockState().is(tag),
                    "The SMS data tag must exclude terrain, ores, logs, and processed blocks: " + block);
        }
        h.succeed();
    }

    @GameTest
    public void smartMineSelectorDoesNotChainWhenToggleIsOff(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = createSurvivalServerPlayer(h);
        player.setShiftKeyDown(true);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_PICKAXE));
        unlockToolTalent(level, player, "smart_mine_selector");
        SmartMineSelectorService.setEnabledForGameTest(player, false);

        BlockPos trigger = h.absolutePos(new BlockPos(1, 1, 1));
        BlockPos connected = trigger.offset(1, 1, 1);
        level.setBlock(trigger, Blocks.GRANITE.defaultBlockState(), 3);
        level.setBlock(connected, Blocks.GRANITE.defaultBlockState(), 3);
        h.assertTrue(destroyBlockThroughGameMode(player, trigger),
                "The vanilla trigger block should still break while SMS is OFF");
        h.assertTrue(level.getBlockState(connected).is(Blocks.GRANITE),
                "SMS must not mine connected blocks while its per-player toggle is OFF");
        SmartMineSelectorService.clearForGameTest(player);
        h.succeed();
    }

    @GameTest
    public void smartMineSelectorMatchesExactBlockIdAcrossAllTwentySixDirections(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = createSurvivalServerPlayer(h);
        player.setShiftKeyDown(true);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_PICKAXE));
        unlockToolTalent(level, player, "smart_mine_selector");
        SmartMineSelectorService.setEnabledForGameTest(player, true);

        BlockPos trigger = h.absolutePos(new BlockPos(2, 2, 2));
        BlockPos diagonal = trigger.offset(1, 1, 1);
        BlockPos diorite = trigger.east();
        BlockPos stone = trigger.north();
        BlockPos deepslate = trigger.offset(0, 1, -1);
        BlockPos sand = trigger.offset(-1, 0, 0);
        BlockPos basalt = trigger.offset(0, 1, 1);
        level.setBlock(trigger, Blocks.GRANITE.defaultBlockState(), 3);
        level.setBlock(diagonal, Blocks.GRANITE.defaultBlockState(), 3);
        level.setBlock(diorite, Blocks.DIORITE.defaultBlockState(), 3);
        level.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(deepslate, Blocks.DEEPSLATE.defaultBlockState(), 3);
        level.setBlock(sand, Blocks.SAND.defaultBlockState(), 3);
        level.setBlock(basalt, Blocks.BASALT.defaultBlockState(), 3);

        h.assertTrue(destroyBlockThroughGameMode(player, trigger),
                "The vanilla trigger Granite block must break");
        SmartMineSelectorService.processJobForGameTest(player);
        h.assertTrue(level.getBlockState(diagonal).isAir(),
                "The same Granite ID must be discovered diagonally through 26-direction adjacency");
        h.assertTrue(level.getBlockState(diorite).is(Blocks.DIORITE)
                        && level.getBlockState(stone).is(Blocks.STONE)
                        && level.getBlockState(deepslate).is(Blocks.DEEPSLATE)
                        && level.getBlockState(sand).is(Blocks.SAND)
                        && level.getBlockState(basalt).is(Blocks.BASALT),
                "Different block IDs and excluded terrain blocks must not be chained");
        SmartMineSelectorService.clearForGameTest(player);
        h.succeed();
    }

    @GameTest
    public void smartMineSelectorRequiresMatchingPickaxeOrShovelClass(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        ItemStack shovel = new ItemStack(Items.DIAMOND_SHOVEL);
        player.setItemSlot(EquipmentSlot.MAINHAND, pickaxe);
        h.assertTrue(SmartMineSelectorService.matchesToolForGameTest(player,
                        Blocks.GRANITE.defaultBlockState(), pickaxe)
                        && SmartMineSelectorService.matchesToolForGameTest(player,
                        Blocks.CALCITE.defaultBlockState(), pickaxe),
                "Pickaxes must match the five pickaxe-only SMS blocks");
        h.assertTrue(!SmartMineSelectorService.matchesToolForGameTest(player,
                        Blocks.GRAVEL.defaultBlockState(), pickaxe)
                        && !SmartMineSelectorService.matchesToolForGameTest(player,
                        Blocks.CLAY.defaultBlockState(), pickaxe),
                "Pickaxes must not match Gravel or Clay");
        player.setItemSlot(EquipmentSlot.MAINHAND, shovel);
        h.assertTrue(SmartMineSelectorService.matchesToolForGameTest(player,
                        Blocks.GRAVEL.defaultBlockState(), shovel)
                        && SmartMineSelectorService.matchesToolForGameTest(player,
                        Blocks.CLAY.defaultBlockState(), shovel),
                "Shovels must match Gravel and Clay");
        h.assertTrue(!SmartMineSelectorService.matchesToolForGameTest(player,
                        Blocks.GRANITE.defaultBlockState(), shovel),
                "Shovels must not match the five pickaxe-only SMS blocks");
        h.succeed();
    }

    @GameTest
    public void smartMineSelectorQueueProcessesAtMostThirtyTwoBlocksPerTick(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = createSurvivalServerPlayer(h);
        player.setShiftKeyDown(true);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_PICKAXE));
        unlockToolTalent(level, player, "smart_mine_selector");
        SmartMineSelectorService.setEnabledForGameTest(player, true);

        BlockPos trigger = h.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(trigger, Blocks.GRANITE.defaultBlockState(), 3);
        int total = 0;
        for (int x = 1; x <= 5; x++) {
            for (int y = 0; y < 4; y++) {
                for (int z = 0; z < 4; z++) {
                    level.setBlock(trigger.offset(x, y, z), Blocks.GRANITE.defaultBlockState(), 3);
                    total++;
                }
            }
        }
        h.assertTrue(total == 80, "The bounded queue fixture must contain eighty connected blocks");
        h.assertTrue(destroyBlockThroughGameMode(player, trigger),
                "The vanilla trigger block must start the queued SMS action");

        SmartMineSelectorService.processJobForGameTest(player);
        h.assertTrue(SmartMineSelectorService.getProcessedBlocksForGameTest(player) == 32
                        && SmartMineSelectorService.hasActiveJobForGameTest(player),
                "One server-tick action must process no more than 32 extra blocks");
        SmartMineSelectorService.processJobForGameTest(player);
        h.assertTrue(SmartMineSelectorService.getProcessedBlocksForGameTest(player) == 64
                        && SmartMineSelectorService.hasActiveJobForGameTest(player),
                "The remaining connected blocks must stay queued for a later server tick");
        SmartMineSelectorService.processJobForGameTest(player);
        h.assertTrue(!SmartMineSelectorService.hasActiveJobForGameTest(player),
                "The queue must finish after its final bounded tick");
        for (int x = 1; x <= 5; x++) {
            for (int y = 0; y < 4; y++) {
                for (int z = 0; z < 4; z++) {
                    h.assertTrue(level.getBlockState(trigger.offset(x, y, z)).isAir(),
                            "All eighty connected blocks should be processed across multiple ticks");
                }
            }
        }
        SmartMineSelectorService.clearForGameTest(player);
        h.succeed();
    }

    @GameTest
    public void smartMineSelectorPreservesSilkTouchAndFortuneVanillaDrops(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);

        ServerPlayer silkPlayer = createSurvivalServerPlayer(h);
        silkPlayer.setShiftKeyDown(true);
        ItemStack silkPickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        ItemEnchantments.Mutable silk = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        silk.set(enchantments.getOrThrow(Enchantments.SILK_TOUCH), 1);
        silkPickaxe.set(DataComponents.ENCHANTMENTS, silk.toImmutable());
        silkPlayer.setItemSlot(EquipmentSlot.MAINHAND, silkPickaxe);
        unlockToolTalent(level, silkPlayer, "smart_mine_selector");
        SmartMineSelectorService.setEnabledForGameTest(silkPlayer, true);

        BlockPos graniteTrigger = h.absolutePos(new BlockPos(2, 1, 2));
        BlockPos graniteChain = graniteTrigger.east();
        level.setBlock(graniteTrigger, Blocks.GRANITE.defaultBlockState(), 3);
        level.setBlock(graniteChain, Blocks.GRANITE.defaultBlockState(), 3);
        h.assertTrue(destroyBlockThroughGameMode(silkPlayer, graniteTrigger),
                "Silk Touch trigger block must break through the real GameMode path");
        SmartMineSelectorService.processJobForGameTest(silkPlayer);
        boolean graniteDropped = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new AABB(graniteTrigger).inflate(4.0D)).stream()
                .anyMatch(entity -> entity.getItem().is(Blocks.GRANITE.asItem()));
        int graniteDropCount = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new AABB(graniteTrigger).inflate(4.0D)).stream()
                .filter(entity -> entity.getItem().is(Blocks.GRANITE.asItem()))
                .mapToInt(entity -> entity.getItem().getCount()).sum();
        h.assertTrue(graniteDropped && graniteDropCount >= 2,
                "Both the vanilla trigger and SMS chain must retain Silk Touch through Block.getDrops");

        ServerPlayer fortunePlayer = createSurvivalServerPlayer(h);
        fortunePlayer.setShiftKeyDown(true);
        ItemStack fortuneShovel = new ItemStack(Items.DIAMOND_SHOVEL);
        ItemEnchantments.Mutable fortune = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        fortune.set(enchantments.getOrThrow(Enchantments.FORTUNE), 3);
        fortuneShovel.set(DataComponents.ENCHANTMENTS, fortune.toImmutable());
        fortunePlayer.setItemSlot(EquipmentSlot.MAINHAND, fortuneShovel);
        unlockToolTalent(level, fortunePlayer, "smart_mine_selector");
        SmartMineSelectorService.setEnabledForGameTest(fortunePlayer, true);

        BlockPos gravelTrigger = h.absolutePos(new BlockPos(2, 1, 10));
        level.setBlock(gravelTrigger.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(gravelTrigger, Blocks.GRAVEL.defaultBlockState(), 3);
        for (int i = 1; i <= 48; i++) {
            BlockPos pos = gravelTrigger.offset((i - 1) % 4 + 1, 0, (i - 1) / 4);
            level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(pos, Blocks.GRAVEL.defaultBlockState(), 3);
        }
        // Fix the world RNG once before the real vanilla break + SMS chain.
        // Previewing Block.getDrops on these same positions consumes the loot RNG
        // streams and makes the subsequent real chain depend on already-advanced state.
        level.getRandom().setSeed(0x5EEDL);
        h.assertTrue(destroyBlockThroughGameMode(fortunePlayer, gravelTrigger),
                "Fortune III Gravel trigger must break through the real GameMode path");
        h.assertTrue(SmartMineSelectorService.hasActiveJobForGameTest(fortunePlayer),
                "The real destroyBlock tail must queue the connected Fortune Gravel blocks");
        ItemStack queuedFortuneTool = SmartMineSelectorService.getJobToolForGameTest(fortunePlayer);
        h.assertTrue(queuedFortuneTool.get(DataComponents.ENCHANTMENTS).equals(fortune.toImmutable()),
                "The queued SMS job must preserve the exact Fortune III tool passed to vanilla Block.getDrops.");
        // Do not reseed or preview again: the chain must consume the live RNG sequence
        // exactly as a real player-triggered break would.
        SmartMineSelectorService.processJobForGameTest(fortunePlayer);
        h.assertTrue(SmartMineSelectorService.hasActiveJobForGameTest(fortunePlayer)
                        && SmartMineSelectorService.getProcessedBlocksForGameTest(fortunePlayer) == 32,
                "The first SMS tick must process exactly 32 queued Fortune Gravel blocks; processed="
                        + SmartMineSelectorService.getProcessedBlocksForGameTest(fortunePlayer));
        SmartMineSelectorService.processJobForGameTest(fortunePlayer);
        h.assertTrue(!SmartMineSelectorService.hasActiveJobForGameTest(fortunePlayer),
                "The Fortune Gravel chain must be fully processed before its drops are inspected");
        int flintCount = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new AABB(gravelTrigger).inflate(12.0D)).stream()
                .filter(entity -> entity.getItem().is(Items.FLINT))
                .mapToInt(entity -> entity.getItem().getCount()).sum();
        int gravelDropCount = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new AABB(gravelTrigger).inflate(12.0D)).stream()
                .filter(entity -> entity.getItem().is(Blocks.GRAVEL.asItem()))
                .mapToInt(entity -> entity.getItem().getCount()).sum();
        h.assertTrue(flintCount + gravelDropCount >= 49,
                "The vanilla Gravel/Flint loot table must produce one valid drop for the trigger and all 48 SMS blocks; flint="
                        + flintCount + ", gravel=" + gravelDropCount);
        SmartMineSelectorService.clearForGameTest(silkPlayer);
        SmartMineSelectorService.clearForGameTest(fortunePlayer);
        h.succeed();
    }

    @GameTest
    public void smartMineSelectorExcludesPlayerPlacedTargetsAndProtectsFinalDurability(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = createSurvivalServerPlayer(h);
        player.setShiftKeyDown(true);
        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        pickaxe.setDamageValue(pickaxe.getMaxDamage() - 2);
        player.setItemSlot(EquipmentSlot.MAINHAND, pickaxe);
        unlockToolTalent(level, player, "smart_mine_selector");
        SmartMineSelectorService.setEnabledForGameTest(player, true);

        BlockPos trigger = h.absolutePos(new BlockPos(1, 1, 1));
        BlockPos natural = trigger.east();
        BlockPos placed = trigger.offset(1, 1, 1);
        level.setBlock(trigger, Blocks.GRANITE.defaultBlockState(), 3);
        level.setBlock(natural, Blocks.GRANITE.defaultBlockState(), 3);
        level.setBlock(placed, Blocks.GRANITE.defaultBlockState(), 3);
        PlayerPlacedBlockData.get(level).add(placed);

        h.assertTrue(destroyBlockThroughGameMode(player, trigger),
                "A trigger with two durability remaining must break normally");
        h.assertTrue(pickaxe.getMaxDamage() - pickaxe.getDamageValue() == 1,
                "Vanilla trigger damage must leave the tool at one durability");
        h.assertTrue(level.getBlockState(natural).is(Blocks.GRANITE)
                        && level.getBlockState(placed).is(Blocks.GRANITE),
                "SMS must not start another chain block after the trigger leaves only one durability");
        SmartMineSelectorService.clearForGameTest(player);

        ServerPlayer oneDurabilityPlayer = createSurvivalServerPlayer(h);
        oneDurabilityPlayer.setShiftKeyDown(true);
        ItemStack almostBroken = new ItemStack(Items.IRON_PICKAXE);
        almostBroken.setDamageValue(almostBroken.getMaxDamage() - 1);
        oneDurabilityPlayer.setItemSlot(EquipmentSlot.MAINHAND, almostBroken);
        unlockToolTalent(level, oneDurabilityPlayer, "smart_mine_selector");
        SmartMineSelectorService.setEnabledForGameTest(oneDurabilityPlayer, true);
        BlockPos protectedTrigger = h.absolutePos(new BlockPos(5, 1, 1));
        level.setBlock(protectedTrigger, Blocks.GRANITE.defaultBlockState(), 3);
        boolean broken = destroyBlockThroughGameMode(oneDurabilityPlayer, protectedTrigger);
        h.assertTrue(!broken && level.getBlockState(protectedTrigger).is(Blocks.GRANITE),
                "BEFORE must cancel the vanilla trigger break when only one durability remains");
        h.assertTrue(almostBroken.getMaxDamage() - almostBroken.getDamageValue() == 1,
                "The last durability point must remain intact");
        SmartMineSelectorService.clearForGameTest(oneDurabilityPlayer);
        h.succeed();
    }


    @GameTest
    public void smartMineSelectorPreviewRequiresPermanentUnlockAndEnabledToggle(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        player.setItemSlot(EquipmentSlot.MAINHAND, pickaxe);
        BlockPos target = h.absolutePos(new BlockPos(1, 1, 1));
        BlockState granite = Blocks.GRANITE.defaultBlockState();
        h.assertTrue(!SmartMineSelectorService.canPreview(player, target, granite, pickaxe),
                "SMS preview must remain hidden before the permanent advancement is unlocked");
        unlockToolTalent(h.getLevel(), player, "smart_mine_selector");
        h.assertTrue(!SmartMineSelectorService.canPreview(player, target, granite, pickaxe),
                "SMS preview must remain hidden while the per-player toggle is OFF");
        SmartMineSelectorService.setEnabledForGameTest(player, true);
        h.assertTrue(SmartMineSelectorService.canPreview(player, target, granite, pickaxe),
                "SMS preview must appear only after both unlock and ON state");
        PlayerPlacedBlockData.get(h.getLevel()).add(target);
        h.assertTrue(SmartMineSelectorService.canPreview(player, target, granite, pickaxe),
                "SMS preview must include eligible blocks even when they carry a player-placement marker");
        SmartMineSelectorService.clearForGameTest(player);
        h.succeed();
    }

    @GameTest
    public void smartMineSelectorCanChainPlayerPlacedBlocks(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = createSurvivalServerPlayer(h);
        player.setShiftKeyDown(true);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_PICKAXE));
        unlockToolTalent(level, player, "smart_mine_selector");
        SmartMineSelectorService.setEnabledForGameTest(player, true);

        BlockPos trigger = h.absolutePos(new BlockPos(1, 1, 1));
        BlockPos natural = trigger.east();
        BlockPos placed = trigger.offset(1, 1, 1);
        level.setBlock(trigger, Blocks.GRANITE.defaultBlockState(), 3);
        level.setBlock(natural, Blocks.GRANITE.defaultBlockState(), 3);
        level.setBlock(placed, Blocks.GRANITE.defaultBlockState(), 3);
        PlayerPlacedBlockData.get(level).add(placed);

        h.assertTrue(destroyBlockThroughGameMode(player, trigger),
                "Natural trigger Granite must start the SMS chain");
        SmartMineSelectorService.processJobForGameTest(player);
        h.assertTrue(level.getBlockState(natural).isAir(),
                "Natural connected Granite must be processed");
        h.assertTrue(level.getBlockState(placed).isAir(),
                "A player-placed Granite block must remain eligible for the SMS chain");
        SmartMineSelectorService.clearForGameTest(player);
        h.succeed();
    }


    @GameTest
    public void broadworkToggleIsOffByDefaultIsolatedAndRequiresOneOfFourToolClasses(GameTestHelper h) {
        ServerPlayer first = createSurvivalServerPlayer(h);
        ServerPlayer second = createSurvivalServerPlayer(h);
        first.getInventory().setItem(0, new ItemStack(Items.IRON_HOE));
        unlockToolTalent(h.getLevel(), first, "broadwork");
        unlockToolTalent(h.getLevel(), second, "broadwork");

        h.assertTrue(!BroadworkService.isEnabledForGameTest(first)
                        && !BroadworkService.isEnabledForGameTest(second),
                "Broadwork must default OFF independently for each player UUID");
        h.assertTrue(BroadworkService.isValidToolForGameTest(new ItemStack(Items.IRON_PICKAXE))
                        && BroadworkService.isValidToolForGameTest(new ItemStack(Items.IRON_AXE))
                        && BroadworkService.isValidToolForGameTest(new ItemStack(Items.IRON_SHOVEL))
                        && BroadworkService.isValidToolForGameTest(new ItemStack(Items.IRON_HOE))
                        && !BroadworkService.isValidToolForGameTest(new ItemStack(Items.STICK)),
                "Broadwork accepts only Pickaxe, Axe, Shovel, or Hoe");
        BroadworkService.setEnabledForGameTest(first, true);
        h.assertTrue(BroadworkService.isEnabledForGameTest(first)
                        && !BroadworkService.isEnabledForGameTest(second),
                "Enabling Broadwork must affect only the unlocked player's UUID");
        BroadworkService.clearForGameTest(first);
        BroadworkService.clearForGameTest(second);
        h.succeed();
    }

    @GameTest
    public void broadworkAreaUsesFourYawQuadrantsAndPitchThreshold(GameTestHelper h) {
        BlockPos center = h.absolutePos(new BlockPos(4, 4, 4));
        List<BlockPos> north = BroadworkService.collectAreaForGameTest(center, 180.0F, 0.0F);
        List<BlockPos> east = BroadworkService.collectAreaForGameTest(center, 270.0F, 0.0F);
        List<BlockPos> south = BroadworkService.collectAreaForGameTest(center, 0.0F, 0.0F);
        List<BlockPos> west = BroadworkService.collectAreaForGameTest(center, 90.0F, 0.0F);
        h.assertTrue(north.size() == 9 && north.stream().allMatch(pos -> pos.getZ() == center.getZ()),
                "North-facing horizontal camera must use the vertical X-Y plane");
        h.assertTrue(south.size() == 9 && south.stream().allMatch(pos -> pos.getZ() == center.getZ()),
                "South-facing horizontal camera must use the vertical X-Y plane");
        h.assertTrue(east.size() == 9 && east.stream().allMatch(pos -> pos.getX() == center.getX()),
                "East-facing horizontal camera must use the vertical Z-Y plane");
        h.assertTrue(west.size() == 9 && west.stream().allMatch(pos -> pos.getX() == center.getX()),
                "West-facing horizontal camera must use the vertical Z-Y plane");

        for (float yaw : new float[]{0.0F, 90.0F, 180.0F, 270.0F}) {
            List<BlockPos> horizontal = BroadworkService.collectAreaForGameTest(center, yaw, 45.0F);
            h.assertTrue(horizontal.size() == 9
                            && horizontal.stream().allMatch(pos -> pos.getY() == center.getY()),
                    "Pitch >= 45 degrees must use the horizontal X-Z plane for yaw " + yaw);
        }
        List<BlockPos> lookingUp = BroadworkService.collectAreaForGameTest(center, 180.0F, -20.0F);
        h.assertTrue(lookingUp.stream().allMatch(pos -> pos.getZ() == center.getZ()),
                "Pitch below 45 degrees, including looking upward, must use the vertical plane");
        h.succeed();
    }

    @GameTest
    public void broadworkBreaksNineBlocksWithoutSneakAndIncludesPlayerPlacedBlocks(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = createSurvivalServerPlayer(h);
        player.setShiftKeyDown(false);
        player.setYRot(0.0F);
        player.setXRot(60.0F);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_PICKAXE));
        unlockToolTalent(level, player, "broadwork");
        BroadworkService.setEnabledForGameTest(player, true);

        BlockPos center = h.absolutePos(new BlockPos(4, 1, 4));
        List<BlockPos> area = BroadworkService.collectAreaForGameTest(center, 0.0F, 60.0F);
        for (BlockPos pos : area) level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
        PlayerPlacedBlockData.get(level).add(area.get(1));
        PlayerPlacedTreeData.get(level).add(area.get(2));

        h.assertTrue(destroyBlockThroughGameMode(player, center),
                "Broadwork must start from an ordinary left-click break without Sneak");
        BroadworkService.processJobForGameTest(player);
        h.assertTrue(!BroadworkService.hasActiveJobForGameTest(player),
                "All eight surrounding blocks must finish in the same server tick as the vanilla trigger");
        for (BlockPos pos : area) {
            h.assertTrue(level.getBlockState(pos).isAir(),
                    "Broadwork must break every compatible block, including player-placed/safeplace-marked blocks");
        }
        BroadworkService.clearForGameTest(player);
        h.succeed();
    }

    @GameTest
    public void broadworkRightClickStripsNinePlayerPlacedLogsWithAxe(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = createSurvivalServerPlayer(h);
        player.setShiftKeyDown(false);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_AXE));
        unlockToolTalent(level, player, "broadwork");
        BroadworkService.setEnabledForGameTest(player, true);

        BlockPos center = h.absolutePos(new BlockPos(4, 1, 4));
        player.setPos(center.getX() + 0.5D, center.getY() + 2.0D, center.getZ() + 0.5D);
        List<BlockPos> area = BroadworkService.collectAreaForGameTest(center, 0.0F, 60.0F);
        for (BlockPos pos : area) {
            level.setBlock(pos, Blocks.OAK_LOG.defaultBlockState(), 3);
            PlayerPlacedBlockData.get(level).add(pos);
            PlayerPlacedTreeData.get(level).add(pos);
        }

        String visibilityCounts = area.stream().map(pos -> pos.equals(center) ? "center"
                : pos.toShortString() + "=" + BroadworkService.visibleSampleCountForGameTest(level, player, pos))
                .collect(java.util.stream.Collectors.joining(", "));
        int changed = BroadworkService.processRightClickForGameTest(
                player, center, 0.0F, 60.0F, net.minecraft.core.Direction.UP);
        h.assertTrue(changed == 9,
                "Vanilla Axe useOn must strip all nine log blocks in one Broadwork right-click action; changed=" + changed + ", stripped=" + area.stream().filter(pos -> level.getBlockState(pos).is(Blocks.STRIPPED_OAK_LOG)).count() + ", visible=" + visibilityCounts);
        for (BlockPos pos : area) {
            h.assertTrue(level.getBlockState(pos).is(Blocks.STRIPPED_OAK_LOG),
                    "A player-placed log must still receive the vanilla strip interaction");
        }
        BroadworkService.clearForGameTest(player);
        h.succeed();
    }

    @GameTest
    public void broadworkPreservesSilkTouchFortuneAndSuppressesSilkTouchOreXp(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        ServerPlayer silkPlayer = createSurvivalServerPlayer(h);
        silkPlayer.setYRot(0.0F);
        silkPlayer.setXRot(60.0F);
        silkPlayer.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_PICKAXE));
        ItemStack silkPickaxe = silkPlayer.getMainHandItem();
        ItemEnchantments.Mutable silk = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        silk.set(enchantments.getOrThrow(Enchantments.SILK_TOUCH), 1);
        silkPickaxe.set(DataComponents.ENCHANTMENTS, silk.toImmutable());
        unlockToolTalent(level, silkPlayer, "broadwork");
        BroadworkService.setEnabledForGameTest(silkPlayer, true);

        BlockPos silkCenter = h.absolutePos(new BlockPos(2, 1, 2));
        List<BlockPos> silkArea = BroadworkService.collectAreaForGameTest(silkCenter, 0.0F, 60.0F);
        for (BlockPos pos : silkArea) level.setBlock(pos, Blocks.COAL_ORE.defaultBlockState(), 3);
        h.assertTrue(destroyBlockThroughGameMode(silkPlayer, silkCenter),
                "Silk Touch Broadwork trigger must break through the real GameMode path");
        h.assertTrue(BroadworkService.hasActiveJobForGameTest(silkPlayer),
                "The real destroyBlock tail must queue the eight surrounding Silk Touch blocks");
        BroadworkService.processJobForGameTest(silkPlayer);
        h.assertTrue(!BroadworkService.hasActiveJobForGameTest(silkPlayer),
                "All Silk Touch blocks must complete in one server tick");
        int oreDrops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new AABB(silkCenter).inflate(5.0D)).stream()
                .filter(entity -> entity.getItem().is(Blocks.COAL_ORE.asItem()))
                .mapToInt(entity -> entity.getItem().getCount()).sum();
        int coalDrops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new AABB(silkCenter).inflate(5.0D)).stream()
                .filter(entity -> entity.getItem().is(Items.COAL))
                .mapToInt(entity -> entity.getItem().getCount()).sum();
        int silkXp = level.getEntitiesOfClass(ExperienceOrb.class, new AABB(silkCenter).inflate(5.0D)).size();
        h.assertTrue(oreDrops == 9 && coalDrops == 0 && silkXp == 0,
                "Silk Touch must preserve all nine ore blocks and suppress extra ore XP; oreDrops=" + oreDrops
                        + ", coalDrops=" + coalDrops + ", xpOrbs=" + silkXp
                        + ", pitch=" + silkPlayer.getXRot() + ", yaw=" + silkPlayer.getYRot());

        ServerPlayer fortunePlayer = createSurvivalServerPlayer(h);
        fortunePlayer.setYRot(0.0F);
        fortunePlayer.setXRot(60.0F);
        ItemStack fortunePickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        ItemEnchantments.Mutable fortune = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        fortune.set(enchantments.getOrThrow(Enchantments.FORTUNE), 3);
        fortunePickaxe.set(DataComponents.ENCHANTMENTS, fortune.toImmutable());
        fortunePlayer.setItemSlot(EquipmentSlot.MAINHAND, fortunePickaxe);
        unlockToolTalent(level, fortunePlayer, "broadwork");
        BroadworkService.setEnabledForGameTest(fortunePlayer, true);
        BlockPos fortuneCenter = h.absolutePos(new BlockPos(10, 1, 2));
        List<BlockPos> fortuneArea = BroadworkService.collectAreaForGameTest(fortuneCenter, 0.0F, 60.0F);
        for (BlockPos pos : fortuneArea) level.setBlock(pos, Blocks.COAL_ORE.defaultBlockState(), 3);
        // Fix the world RNG so Fortune's probabilistic bonus is reproducible in both CI profiles.
        level.getRandom().setSeed(0x5EEDL);
        h.assertTrue(destroyBlockThroughGameMode(fortunePlayer, fortuneCenter),
                "Fortune III Broadwork trigger must break through the real GameMode path");
        BroadworkService.processJobForGameTest(fortunePlayer);
        int fortuneCoal = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new AABB(fortuneCenter).inflate(5.0D)).stream()
                .filter(entity -> entity.getItem().is(Items.COAL))
                .mapToInt(entity -> entity.getItem().getCount()).sum();
        h.assertTrue(fortuneCoal > 9,
                "Fortune III must affect the drops of the connected Broadwork blocks; fortuneCoal=" + fortuneCoal);
        BroadworkService.clearForGameTest(silkPlayer);
        BroadworkService.clearForGameTest(fortunePlayer);
        h.succeed();
    }

    @GameTest
    public void broadworkProtectsFinalDurabilityForLeftAndRightActions(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer leftPlayer = createSurvivalServerPlayer(h);
        leftPlayer.setYRot(0.0F);
        leftPlayer.setXRot(60.0F);
        ItemStack leftPickaxe = new ItemStack(Items.IRON_PICKAXE);
        leftPickaxe.setDamageValue(leftPickaxe.getMaxDamage() - 3);
        leftPlayer.setItemSlot(EquipmentSlot.MAINHAND, leftPickaxe);
        unlockToolTalent(level, leftPlayer, "broadwork");
        BroadworkService.setEnabledForGameTest(leftPlayer, true);
        BlockPos leftCenter = h.absolutePos(new BlockPos(2, 1, 12));
        List<BlockPos> leftArea = BroadworkService.collectAreaForGameTest(leftCenter, 0.0F, 60.0F);
        for (BlockPos pos : leftArea) level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
        h.assertTrue(destroyBlockThroughGameMode(leftPlayer, leftCenter),
                "The left-click trigger should consume one durability and queue the surrounding blocks");
        h.assertTrue(BroadworkService.hasActiveJobForGameTest(leftPlayer),
                "The left-click chain should start while two durability points remain");
        BroadworkService.processJobForGameTest(leftPlayer);
        h.assertTrue(!BroadworkService.hasActiveJobForGameTest(leftPlayer)
                        && leftPlayer.getMainHandItem().getMaxDamage()
                        - leftPlayer.getMainHandItem().getDamageValue() == 1
                        && level.getBlockState(leftArea.get(1)).isAir()
                        && leftArea.subList(2, 9).stream().allMatch(pos -> level.getBlockState(pos).is(Blocks.STONE)),
                "The left-click helper must break one chained block, then preserve the final durability point");

        ServerPlayer lastPointPlayer = createSurvivalServerPlayer(h);
        lastPointPlayer.setYRot(0.0F);
        lastPointPlayer.setXRot(60.0F);
        ItemStack lastPointPickaxe = new ItemStack(Items.IRON_PICKAXE);
        lastPointPickaxe.setDamageValue(lastPointPickaxe.getMaxDamage() - 1);
        lastPointPlayer.setItemSlot(EquipmentSlot.MAINHAND, lastPointPickaxe);
        unlockToolTalent(level, lastPointPlayer, "broadwork");
        BroadworkService.setEnabledForGameTest(lastPointPlayer, true);
        BlockPos lastPointCenter = h.absolutePos(new BlockPos(6, 1, 12));
        level.setBlock(lastPointCenter, Blocks.STONE.defaultBlockState(), 3);
        h.assertTrue(!destroyBlockThroughGameMode(lastPointPlayer, lastPointCenter)
                        && level.getBlockState(lastPointCenter).is(Blocks.STONE)
                        && lastPointPlayer.getMainHandItem().getMaxDamage()
                        - lastPointPlayer.getMainHandItem().getDamageValue() == 1,
                "Broadwork BEFORE must cancel its trigger block at one remaining durability");

        ServerPlayer rightPlayer = createSurvivalServerPlayer(h);
        ItemStack rightAxe = new ItemStack(Items.IRON_AXE);
        rightAxe.setDamageValue(rightAxe.getMaxDamage() - 2);
        rightPlayer.setItemSlot(EquipmentSlot.MAINHAND, rightAxe);
        unlockToolTalent(level, rightPlayer, "broadwork");
        BroadworkService.setEnabledForGameTest(rightPlayer, true);
        BlockPos rightCenter = h.absolutePos(new BlockPos(10, 1, 12));
        List<BlockPos> rightArea = BroadworkService.collectAreaForGameTest(rightCenter, 0.0F, 60.0F);
        for (BlockPos pos : rightArea) level.setBlock(pos, Blocks.OAK_LOG.defaultBlockState(), 3);
        int changed = BroadworkService.processRightClickForGameTest(
                rightPlayer, rightCenter, 0.0F, 60.0F, net.minecraft.core.Direction.UP);
        h.assertTrue(changed == 1
                        && rightPlayer.getMainHandItem().getMaxDamage()
                        - rightPlayer.getMainHandItem().getDamageValue() == 1,
                "Right-click Broadwork must process one successful strip and preserve the final durability");
        h.assertTrue(level.getBlockState(rightCenter).is(Blocks.STRIPPED_OAK_LOG)
                        && rightArea.subList(1, 9).stream().allMatch(pos -> level.getBlockState(pos).is(Blocks.OAK_LOG)),
                "Right-click Broadwork must stop before stripping a second block at one durability");
        BroadworkService.clearForGameTest(leftPlayer);
        BroadworkService.clearForGameTest(lastPointPlayer);
        BroadworkService.clearForGameTest(rightPlayer);
        h.succeed();
    }


    @GameTest
    public void broadworkOrientationModeCyclesWithoutChangingToggle(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = createSurvivalServerPlayer(h);
        unlockToolTalent(level, player, "broadwork");
        BroadworkService.setEnabledForGameTest(player, true);
        BroadworkService.setOrientationModeForGameTest(player, BroadworkOrientationMode.AUTO);
        h.assertTrue(BroadworkService.isEnabledForGameTest(player)
                        && BroadworkService.orientationModeForGameTest(player) == BroadworkOrientationMode.AUTO,
                "A new Broadwork session starts in AUTO; enabled is independently controlled");
        h.assertTrue(BroadworkService.shouldCycleOrientation(true, false)
                        && BroadworkService.shouldCycleOrientation(false, true)
                        && !BroadworkService.shouldCycleOrientation(false, false),
                "Either Ctrl key with the live Broadwork KeyMapping must select mode cycling; no Ctrl selects toggle");
        BroadworkService.cycleOrientationForGameTest(player);
        h.assertTrue(BroadworkService.orientationModeForGameTest(player) == BroadworkOrientationMode.HORIZONTAL
                        && BroadworkService.isEnabledForGameTest(player),
                "Ctrl + the remappable Broadwork key cycles AUTO to HORIZONTAL without toggling ON/OFF");
        BroadworkService.cycleOrientationForGameTest(player);
        h.assertTrue(BroadworkService.orientationModeForGameTest(player) == BroadworkOrientationMode.VERTICAL
                        && BroadworkService.isEnabledForGameTest(player),
                "The second modifier cycle selects VERTICAL and preserves enabled state");
        BroadworkService.cycleOrientationForGameTest(player);
        h.assertTrue(BroadworkService.orientationModeForGameTest(player) == BroadworkOrientationMode.AUTO
                        && BroadworkService.isEnabledForGameTest(player),
                "The third modifier cycle returns to AUTO and preserves enabled state");
        BroadworkService.clearForGameTest(player);
        h.succeed();
    }

    @GameTest
    public void broadworkAutoOrientationUsesAbsolutePitchAndTopBottomHitFaces(GameTestHelper h) {
        BlockPos center = h.absolutePos(new BlockPos(4, 2, 4));
        List<BlockPos> lookingUp = BroadworkService.collectAreaForGameTest(
                center, 0.0F, -65.0F, BroadworkOrientationMode.AUTO, net.minecraft.core.Direction.NORTH);
        h.assertTrue(lookingUp.stream().allMatch(pos -> pos.getY() == center.getY())
                        && lookingUp.size() == 9,
                "AUTO must choose horizontal X-Z when the camera looks up at pitch -65 degrees");

        List<BlockPos> shallowTopFace = BroadworkService.collectAreaForGameTest(
                center, 90.0F, 12.0F, BroadworkOrientationMode.AUTO, net.minecraft.core.Direction.UP);
        h.assertTrue(shallowTopFace.stream().allMatch(pos -> pos.getY() == center.getY()),
                "A shallow camera angle hitting the UP face must choose horizontal X-Z");

        List<BlockPos> shallowBottomFace = BroadworkService.collectAreaForGameTest(
                center, 90.0F, -12.0F, BroadworkOrientationMode.AUTO, net.minecraft.core.Direction.DOWN);
        h.assertTrue(shallowBottomFace.stream().allMatch(pos -> pos.getY() == center.getY()),
                "A shallow camera angle hitting the DOWN face must choose horizontal X-Z");

        List<BlockPos> shallowSideFace = BroadworkService.collectAreaForGameTest(
                center, 90.0F, 12.0F, BroadworkOrientationMode.AUTO, net.minecraft.core.Direction.WEST);
        h.assertTrue(shallowSideFace.stream().allMatch(pos -> pos.getX() == center.getX()),
                "A shallow side-face hit must choose vertical Z-Y for the West yaw quadrant");

        List<BlockPos> forcedHorizontal = BroadworkService.collectAreaForGameTest(
                center, 0.0F, 2.0F, BroadworkOrientationMode.HORIZONTAL, net.minecraft.core.Direction.NORTH);
        List<BlockPos> forcedVertical = BroadworkService.collectAreaForGameTest(
                center, 0.0F, -65.0F, BroadworkOrientationMode.VERTICAL, net.minecraft.core.Direction.NORTH);
        h.assertTrue(forcedHorizontal.stream().allMatch(pos -> pos.getY() == center.getY())
                        && forcedVertical.stream().allMatch(pos -> pos.getZ() == center.getZ()),
                "Explicit HORIZONTAL/VERTICAL overrides must ignore camera pitch");
        h.succeed();
    }

    @GameTest
    public void broadworkVisibilitySkipsFullyOccludedBlocksAndAllowsVisibleCorner(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = createSurvivalServerPlayer(h);
        BlockPos origin = h.absolutePos(new BlockPos(4, 1, 5));
        BlockPos candidate = h.absolutePos(new BlockPos(4, 1, 4));
        player.setPos(candidate.getX() - 3.5D, candidate.getY() + 0.88D, candidate.getZ() - 0.5D);
        BlockPos wallA = h.absolutePos(new BlockPos(2, 1, 3));
        BlockPos wallB = h.absolutePos(new BlockPos(2, 1, 4));
        BlockPos wallC = h.absolutePos(new BlockPos(2, 2, 4));
        BlockPos wallD = h.absolutePos(new BlockPos(2, 2, 3));

        level.setBlock(candidate, Blocks.OAK_LOG.defaultBlockState(), 3);
        level.setBlock(wallA, Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(wallB, Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(wallC, Blocks.STONE.defaultBlockState(), 3);
        h.assertTrue(BroadworkService.visibleSampleCountForGameTest(level, player, candidate) == 1,
                "Exactly one inset corner ray should pass the partial wall; visible samples=" + BroadworkService.visibleSampleCountForGameTest(level, player, candidate));
        h.assertTrue(BroadworkVisibility.isVisible(level, player, origin, candidate),
                "One visible corner ray makes the candidate eligible");

        level.setBlock(wallD, Blocks.STONE.defaultBlockState(), 3);
        h.assertTrue(BroadworkService.visibleSampleCountForGameTest(level, player, candidate) == 0
                        && !BroadworkVisibility.isVisible(level, player, origin, candidate),
                "A complete wall must block center and all four corner rays");

        ServerPlayer axePlayer = createSurvivalServerPlayer(h);
        axePlayer.setPos(candidate.getX() - 3.5D, candidate.getY() + 0.88D, candidate.getZ() - 0.5D);
        ItemStack axe = new ItemStack(Items.IRON_AXE);
        axePlayer.setItemSlot(EquipmentSlot.MAINHAND, axe);
        unlockToolTalent(level, axePlayer, "broadwork");
        BroadworkService.setEnabledForGameTest(axePlayer, true);
        BroadworkService.setOrientationModeForGameTest(axePlayer, BroadworkOrientationMode.VERTICAL);
        level.setBlock(origin, Blocks.OAK_LOG.defaultBlockState(), 3);
        level.setBlock(candidate, Blocks.OAK_LOG.defaultBlockState(), 3);

        int hiddenChanged = BroadworkService.processRightClickForGameTest(
                axePlayer, origin, 90.0F, 0.0F, net.minecraft.core.Direction.WEST);
        h.assertTrue(hiddenChanged == 1 && level.getBlockState(origin).is(Blocks.STRIPPED_OAK_LOG)
                        && level.getBlockState(candidate).is(Blocks.OAK_LOG) && axe.getDamageValue() == 1,
                "A fully hidden neighbor must be skipped without consuming its durability");

        level.setBlock(wallD, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(origin, Blocks.OAK_LOG.defaultBlockState(), 3);
        int cornerVisibleChanged = BroadworkService.processRightClickForGameTest(
                axePlayer, origin, 90.0F, 0.0F, net.minecraft.core.Direction.WEST);
        h.assertTrue(cornerVisibleChanged == 2 && level.getBlockState(candidate).is(Blocks.STRIPPED_OAK_LOG)
                        && axe.getDamageValue() == 3,
                "A candidate with one visible corner ray must be processed normally");
        BroadworkService.clearForGameTest(player);
        BroadworkService.clearForGameTest(axePlayer);
        h.succeed();
    }


    @GameTest
    public void broadworkTopFaceGrassUsesFullHorizontalNineCellPlane(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos center = h.absolutePos(new BlockPos(5, 2, 5));
        level.setBlock(center, Blocks.GRASS_BLOCK.defaultBlockState(), 3);
        ServerPlayer player = createSurvivalServerPlayer(h);
        player.setPos(center.getX() - 2.5D, center.getY(), center.getZ() + 0.5D);
        player.setYRot(270.0F);
        player.setXRot(12.0F);
        Direction actualFace = BroadworkService.targetFaceForGameTest(player, center);
        h.assertTrue(actualFace == Direction.UP,
                "The shallow-angle camera ray must actually hit the Grass Block's UP face; actual=" + actualFace);
        List<BlockPos> area = BroadworkService.collectAreaForGameTest(center, player.getYRot(), player.getXRot(),
                BroadworkOrientationMode.AUTO, actualFace);
        h.assertTrue(area.size() == 9 && area.stream().allMatch(pos -> pos.getY() == center.getY()),
                "A shallow UP-face grass target must produce nine horizontal cells on the same Y");
        for (BlockPos pos : area) level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), 3);
        int visible = (int) area.stream().filter(pos -> BroadworkVisibility.isVisibleForPlane(
                level, player, center, pos, area, true, actualFace)).count();
        h.assertTrue(visible == 9, "Top-surface rays must keep all nine selected grass cells visible; visible=" + visible);
        h.succeed();
    }

    @GameTest
    public void utilityTalentUnlocksUseSeparatePermanentCriteriaAndToolRequirements(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = createSurvivalServerPlayer(h);
        ItemStack hoe = new ItemStack(Items.IRON_HOE);
        ItemStack stoneAxe = new ItemStack(Items.STONE_AXE);
        ItemStack stonePickaxe = new ItemStack(Items.STONE_PICKAXE);
        player.getInventory().setItem(0, hoe);
        player.getInventory().setItem(1, stoneAxe);
        player.getInventory().setItem(2, stonePickaxe);
        ToolTalentsService.unlockTalentsFromInventory(player);

        BlockPos cropPos = h.absolutePos(new BlockPos(2, 1, 2));
        BlockState matureWheat = Blocks.WHEAT.defaultBlockState().setValue(
                net.minecraft.world.level.block.CropBlock.AGE,
                net.minecraft.world.level.block.CropBlock.MAX_AGE);
        level.setBlock(cropPos, matureWheat, 3);
        UtilityTalentProgressionService.recordManualBreakForGameTest(
                player, cropPos, matureWheat, new ItemStack(Items.IRON_PICKAXE));
        h.assertTrue(UtilityTalentProgressionService.progressForGameTest(player, "harvester") == 0,
                "Harvester progress must not advance when the mature crop is harvested without a Hoe");
        h.assertTrue(ToolTalentsService.isHarvesterToolForGameTest(hoe)
                        && !ToolTalentsService.isHarvesterToolForGameTest(new ItemStack(Items.IRON_PICKAXE)),
                "Harvester activation must remain restricted to a Hoe");
        int hoeDamage = hoe.getDamageValue();
        for (int i = 0; i < 8; i++) {
            UtilityTalentProgressionService.recordManualBreakForGameTest(player, cropPos, matureWheat, hoe);
        }
        var harvester = level.getServer().getAdvancements().get(
                Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/skill/utility/harvester"));
        h.assertTrue(harvester != null && player.getAdvancements().getOrStartProgress(harvester).isDone()
                        && player.getAdvancements().getOrStartProgress(harvester)
                        .getCriterion("harvest_08").isDone()
                        && hoe.getDamageValue() == hoeDamage,
                "Eight manual mature-crop harvests with Hoe must complete eight separate criteria without Hoe durability loss");

        BlockState granite = Blocks.GRANITE.defaultBlockState();
        BlockPos smsPos = h.absolutePos(new BlockPos(3, 1, 2));
        level.setBlock(smsPos, granite, 3);
        for (int i = 0; i < 16; i++) {
            UtilityTalentProgressionService.recordManualBreakForGameTest(player, smsPos, granite, stonePickaxe);
        }
        var sms = level.getServer().getAdvancements().get(
                Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/skill/utility/smart_mine_selector"));
        h.assertTrue(sms != null && player.getAdvancements().getOrStartProgress(sms).isDone()
                        && player.getAdvancements().getOrStartProgress(sms)
                        .getCriterion("smart_block_16").isDone(),
                "SMS must award 16 independent tagged-block criteria with the matching Pickaxe/Shovel");

        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        BlockPos logPos = h.absolutePos(new BlockPos(4, 1, 2));
        level.setBlock(logPos, log, 3);
        for (int i = 0; i < 24; i++) {
            UtilityTalentProgressionService.recordManualBreakForGameTest(player, logPos, log, stoneAxe);
        }
        var timber = level.getServer().getAdvancements().get(
                Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/skill/utility/timber"));
        h.assertTrue(timber != null && !player.getAdvancements().getOrStartProgress(timber).isDone()
                        && !UtilityTalentProgressionService.hasIronAxeForGameTest(player),
                "Timber's 24-log counter cannot bypass its separate Iron Axe+ inventory criterion");
        player.getInventory().setItem(3, new ItemStack(Items.IRON_AXE));
        ToolTalentsService.unlockTalentsFromInventory(player);
        h.assertTrue(player.getAdvancements().getOrStartProgress(timber).isDone(),
                "Owning Iron Axe after 24 logs must complete Timber permanently");

        BlockState ore = Blocks.COAL_ORE.defaultBlockState();
        BlockPos orePos = h.absolutePos(new BlockPos(5, 1, 2));
        level.setBlock(orePos, ore, 3);
        for (int i = 0; i < 24; i++) {
            UtilityTalentProgressionService.recordManualBreakForGameTest(player, orePos, ore, stonePickaxe);
        }
        var veinminer = level.getServer().getAdvancements().get(
                Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/skill/utility/veinminer"));
        h.assertTrue(veinminer != null && !player.getAdvancements().getOrStartProgress(veinminer).isDone()
                        && !UtilityTalentProgressionService.hasIronPickaxeForGameTest(player),
                "Veinminer requires both 24 ore and a separate Iron Pickaxe+ inventory criterion");
        player.getInventory().setItem(4, new ItemStack(Items.IRON_PICKAXE));
        ToolTalentsService.unlockTalentsFromInventory(player);
        h.assertTrue(player.getAdvancements().getOrStartProgress(veinminer).isDone(),
                "Owning Iron Pickaxe after 24 ores must complete Veinminer permanently");

        var broadwork = level.getServer().getAdvancements().get(
                Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/skill/utility/broadwork"));
        h.assertTrue(broadwork != null && player.getAdvancements().getOrStartProgress(broadwork).isDone()
                        && UtilityTalentProgressionService.progressForGameTest(player, "broadwork") == 2
                        && UtilityTalentProgressionService.hasBroadworkToolForGameTest(player),
                "Broadwork must unlock only after two other Utility talents and owning one of the four tool classes");
        h.succeed();
    }

    @GameTest
    public void everyTalentTreeNodeUsesCompactTooltipAndSeparateRequirementProgress(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = createSurvivalServerPlayer(h);
        int tested = 0;
        for (var holder : level.getServer().getAdvancements().getAllAdvancements()) {
            if (!"arcanevault".equals(holder.id().getNamespace())
                    || !holder.id().getPath().startsWith("talent_tree/")) continue;
            if (holder.value().display().isEmpty()) continue;
            var display = holder.value().display().orElseThrow();
            var compact = TalentNodeTooltipFormatter.formatCompact(display.title());
            h.assertTrue(compact.size() == 3
                            && compact.get(0).getString().equals(display.title().getString())
                            && compact.get(1).getString().equals("Click to inspect details")
                            && compact.get(2).getString().equals("LOCKED")
                            && compact.stream().noneMatch(line -> line.getString().equals(display.description().getString())
                                    && !display.description().getString().isBlank()),
                    "Every Talent node must use the same three-line compact hover tooltip: " + holder.id());
            var progress = player.getAdvancements().getOrStartProgress(holder);
            var requirements = TalentNodeTooltipFormatter.formatRequirements(holder, progress);
            int criteriaCount = holder.value().criteria().size();
            h.assertTrue(criteriaCount == 0
                            ? requirements.size() == 2 && requirements.get(requirements.size() - 1).getString().contains("No prerequisites")
                            : requirements.size() == criteriaCount + 1,
                    "Ctrl panel must show a separate progress row for each criterion: " + holder.id());
            var full = TalentNodeTooltipFormatter.formatDescription(holder);
            h.assertTrue(full.size() == 1 && full.get(0).getString().equals(display.description().getString()),
                    "Shift panel must read the complete advancement display description: " + holder.id());
            var highlighted = TalentNodeTooltipFormatter.highlightDescription(display.description());
            h.assertTrue(highlighted.getString().equals(display.description().getString()),
                    "Semantic highlight formatting must preserve every node description verbatim: " + holder.id());
            tested++;
        }
        h.assertTrue(tested > 0, "The Talent advancement tree must expose nodes for universal tooltip coverage");
        h.succeed();
    }

    @GameTest
    public void talentNodeInfoPanelAnchorsAndClampsInsideAdvancementFrame(GameTestHelper h) {
        var normal = TalentNodeInfoPanelLayout.compute(10, 20, 234, 113);
        h.assertTrue(normal.panelWidth() == TalentNodeInfoPanelLayout.DEFAULT_WIDTH
                        && normal.panelHeight() == TalentNodeInfoPanelLayout.DEFAULT_HEIGHT
                        && normal.panelRight() == normal.anchorRight()
                        && normal.panelBottom() == normal.anchorBottom()
                        && normal.panelX() >= 10 && normal.panelY() >= 20
                        && normal.panelRight() <= 244 && normal.panelBottom() <= 133,
                "Normal panel viewport must keep a stable size and fixed right/bottom anchors inside the frame");
        var compact = TalentNodeInfoPanelLayout.compute(10, 20, 72, 54);
        h.assertTrue(compact.panelWidth() <= 72 && compact.panelHeight() <= 54
                        && compact.panelX() >= 10 && compact.panelY() >= 20
                        && compact.panelRight() <= 82 && compact.panelBottom() <= 74
                        && compact.panelRight() == compact.anchorRight()
                        && compact.panelBottom() == compact.anchorBottom(),
                "Compact constraints may only move panel left/top edges while retaining its anchors");
        h.assertTrue(TalentNodeInfoPanelLayout.clampScroll(-40, 200, 60) == 0
                        && TalentNodeInfoPanelLayout.clampScroll(500, 200, 60) == 140
                        && TalentNodeInfoPanelLayout.clampScroll(20, 40, 60) == 0,
                "Panel scroll offset must clamp to [0, contentHeight - viewportHeight]");

        var state = new TalentNodeInfoPanelState();
        state.update("arcanevault:talent_tree/root", TalentNodeInfoPanelState.Mode.FULL_DESCRIPTION, 240, 60);
        state.scrollBy(500);
        h.assertTrue(state.scrollOffset() == 180, "Panel scroll must clamp at the content bottom");
        state.update("arcanevault:talent_tree/root", TalentNodeInfoPanelState.Mode.FULL_DESCRIPTION, 240, 60);
        h.assertTrue(state.scrollOffset() == 180, "Same node and modifier must preserve scroll offset");
        state.update("arcanevault:talent_tree/skill/utility/broadwork",
                TalentNodeInfoPanelState.Mode.FULL_DESCRIPTION, 240, 60);
        h.assertTrue(state.scrollOffset() == 0, "Changing hovered node must reset scroll to zero");
        state.scrollBy(45);
        state.update("arcanevault:talent_tree/skill/utility/broadwork",
                TalentNodeInfoPanelState.Mode.REQUIREMENTS, 240, 60);
        h.assertTrue(state.scrollOffset() == 0, "Changing Shift/Ctrl mode must reset scroll to zero");

        java.util.concurrent.atomic.AtomicInteger receivedWidth = new java.util.concurrent.atomic.AtomicInteger(-1);
        var wrapped = TalentNodeInfoPanelLayout.wrap(
                net.minecraft.network.chat.Component.literal("Teks panjang yang harus mengikuti lebar panel"),
                normal.contentWidth(),
                (component, width) -> {
                    receivedWidth.set(width);
                    return java.util.List.of(component.getString(), "baris kedua");
                });
        h.assertTrue(receivedWidth.get() == normal.contentWidth() && wrapped.size() == 2,
                "Text wrapper must receive the exact inner viewport width (runtime delegates to Font.split)");
        h.succeed();
    }

    @GameTest
    public void broadworkMiningUsesEffectiveHardnessAndCompletesPlaneInSameTick(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = createSurvivalServerPlayer(h);
        player.setYRot(270.0F);
        player.setXRot(12.0F);
        player.setShiftKeyDown(false);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_PICKAXE));
        unlockToolTalent(level, player, "broadwork");
        BlockPos center = h.absolutePos(new BlockPos(5, 2, 5));
        List<BlockPos> area = BroadworkService.collectAreaForGameTest(
                center, player.getYRot(), player.getXRot(), BroadworkOrientationMode.AUTO, Direction.UP);
        for (BlockPos pos : area) level.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
        player.setPos(center.getX() - 2.5D, center.getY(), center.getZ() + 0.5D);
        h.assertTrue(BroadworkService.targetFaceForGameTest(player, center) == Direction.UP,
                "Mining test must target the center block's UP face from a shallow angle");

        BroadworkService.setEnabledForGameTest(player, false);
        float baseTargetProgress = level.getBlockState(center).getDestroyProgress(player, level, center);
        BroadworkService.setEnabledForGameTest(player, true);
        List<BlockPos> validCells = BroadworkMiningScaling.collectValidCells(player, level, center);
        float scaledTargetProgress = level.getBlockState(center).getDestroyProgress(player, level, center);
        h.assertTrue(validCells.size() == 9
                        && Math.abs(scaledTargetProgress - baseTargetProgress / 9.0F) < 1.0E-5F,
                "Nine identical valid cells must scale vanilla target destroy progress by 1/9; cells="
                        + validCells.size() + ", base=" + baseTargetProgress + ", scaled=" + scaledTargetProgress);

        float[] mixedProgress = new float[]{0.20F, 0.05F, 0.05F, 0.05F, 0.05F, 0.05F, 0.05F, 0.05F, 0.05F};
        float combined = BroadworkMiningScaling.combinedProgressForGameTest(mixedProgress);
        float scale = BroadworkMiningScaling.scaleForGameTest(mixedProgress[0], mixedProgress);
        h.assertTrue(combined < 0.05F && scale < 0.25F
                        && Math.abs(BroadworkMiningScaling.scaledProgressForGameTest(
                                mixedProgress[0], mixedProgress) - combined) < 1.0E-6F,
                "A soft target must be scaled to reciprocal total time and cannot accelerate harder neighbors");

        // The vanilla target has completed its scaled progress. The server tail job must
        // break all eight neighbors in the same server tick, never leaving a visible ghost plane.
        BroadworkService.prepareBreakForGameTest(player, center, Direction.UP);
        level.destroyBlock(center, false);
        BroadworkService.onVanillaBlockBreakCompleted(player, center, true);
        BroadworkService.processJobForGameTest(player);
        h.assertTrue(!BroadworkService.hasActiveJobForGameTest(player)
                        && area.stream().allMatch(pos -> level.getBlockState(pos).isAir()),
                "Target and all eight selected cells must be air after one server-tick completion pass");

        for (BlockPos pos : area) level.setBlock(pos, Blocks.DEEPSLATE.defaultBlockState(), 3);
        level.setBlock(center, Blocks.STONE.defaultBlockState(), 3);
        BroadworkService.setEnabledForGameTest(player, false);
        float softBase = level.getBlockState(center).getDestroyProgress(player, level, center);
        float hardBase = level.getBlockState(area.get(1)).getDestroyProgress(player, level, area.get(1));
        BroadworkService.setEnabledForGameTest(player, true);
        float mixedTarget = level.getBlockState(center).getDestroyProgress(player, level, center);
        float expectedMixed = BroadworkMiningScaling.combinedProgressForGameTest(
                softBase, hardBase, hardBase, hardBase, hardBase, hardBase, hardBase, hardBase, hardBase);
        h.assertTrue(softBase > hardBase && mixedTarget < hardBase
                        && Math.abs(mixedTarget - expectedMixed) < 1.0E-5F,
                "A soft center must not make the eight Deepslate neighbors mine faster; center="
                        + mixedTarget + ", expected=" + expectedMixed + ", hardBase=" + hardBase);
        BroadworkService.clearForGameTest(player);
        h.succeed();
    }

    private static void unlockToolTalent(ServerLevel level, ServerPlayer player, String talent) {
        var holder = level.getServer().getAdvancements().get(
                Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/skill/utility/" + talent));
        if (holder == null) throw new IllegalStateException("Missing tool Talent advancement: " + talent);
        UtilityTalentProgressionService.completeForGameTest(level, player, talent);
    }

    private static boolean destroyBlockThroughGameMode(ServerPlayer player, BlockPos pos) {
        player.setPos(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
        try {
            Field gameModeField = ServerPlayer.class.getDeclaredField("gameMode");
            gameModeField.setAccessible(true);
            Object gameMode = gameModeField.get(player);
            if (!(gameMode instanceof ServerPlayerGameMode)) {
                throw new IllegalStateException("ServerPlayer has no initialized ServerPlayerGameMode");
            }
            Method destroyBlock = ServerPlayerGameMode.class.getMethod("destroyBlock", BlockPos.class);
            return (boolean) destroyBlock.invoke(gameMode, pos);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not invoke the real ServerPlayerGameMode.destroyBlock path", exception);
        }
    }

    private static int readPenchantProgress(ItemStack stack, Holder<?> enchantment) {
        try {
            Class<?> progressClass = Class.forName(
                    "archives.tater.penchant.component.EnchantmentProgress",
                    false,
                    ToolTalentsGameTests.class.getClassLoader());
            Object progress = progressClass.getMethod("getProgress", ItemStack.class).invoke(null, stack);
            return (int) progressClass.getMethod("getProgress", Holder.class).invoke(progress, enchantment);
        } catch (ReflectiveOperationException | LinkageError exception) {
            throw new IllegalStateException("Penchant 0.6.2 progress component could not be inspected", exception);
        }
    }

    private static void attachTestConnection(ServerPlayer player) {
        try {
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            CommonListenerCookie cookie = CommonListenerCookie.createInitial(player.getGameProfile(), false);
            ServerGamePacketListenerImpl listener = new ServerGamePacketListenerImpl(
                    player.level().getServer(), connection, player, cookie);
            Field connectionField = ServerPlayer.class.getDeclaredField("connection");
            connectionField.setAccessible(true);
            connectionField.set(player, listener);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Unable to attach a packet listener to the GameTest ServerPlayer", exception);
        }
    }

    private static ServerPlayer createSurvivalServerPlayer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = new ServerPlayer(level.getServer(), level,
                new GameProfile(UUID.randomUUID(), "ArcaneVaultGameTest"),
                ClientInformation.createDefault());
        try {
            Field playerModeField = ServerPlayer.class.getDeclaredField("gameMode");
            playerModeField.setAccessible(true);
            Object playerMode = playerModeField.get(player);
            Field modeField = ServerPlayerGameMode.class.getDeclaredField("gameModeForPlayer");
            modeField.setAccessible(true);
            modeField.set(playerMode, GameType.SURVIVAL);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Unable to configure survival ServerPlayer for integration test", exception);
        }
        player.getAbilities().instabuild = false;
        player.getAbilities().mayBuild = true;
        attachTestConnection(player);
        return player;
    }

    @GameTest
    public void talentCategoryParentsAreInformationalAndPartialCardsKeepTheirVisibleHitArea(GameTestHelper helper) {
        helper.assertTrue(TalentNodeTooltipFormatter.isStructuralCategoryPath(
                        "talent_tree/skill/utility"),
                "Utility is a structural category and must not be counted as an unlock prerequisite");
        helper.assertTrue(TalentNodeTooltipFormatter.isStructuralCategoryPath(
                        "talent_tree/passive/resource"),
                "Resource is a structural category and must not be counted as an unlock prerequisite");
        helper.assertTrue(!TalentNodeTooltipFormatter.isStructuralCategoryPath(
                        "talent_tree/skill/utility/alveus"),
                "Alveus is a real Talent node, not a structural category");

        boolean visibleTop = TalentNodeInfoPanelLayout.containsIntersection(
                100, 50, 160, 64, 100, 60, 160, 40, 120, 60);
        boolean outsideTop = TalentNodeInfoPanelLayout.containsIntersection(
                100, 50, 160, 64, 100, 60, 160, 40, 120, 55);
        boolean visibleBottom = TalentNodeInfoPanelLayout.containsIntersection(
                100, 50, 160, 64, 100, 60, 160, 40, 120, 99);
        boolean outsideBottom = TalentNodeInfoPanelLayout.containsIntersection(
                100, 50, 160, 64, 100, 60, 160, 40, 120, 101);
        helper.assertTrue(visibleTop && visibleBottom && !outsideTop && !outsideBottom,
                "A partially clipped Talent card must remain clickable only inside its visible viewport intersection");
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
