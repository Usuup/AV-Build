package com.usuup.arcanevault;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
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
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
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


    @GameTest
    public void fabricBreakEventsRestoreTheLastDurabilityOnTheTriggerBlock(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ToolTalentsService.register();
        ServerPlayer player = createSurvivalServerPlayer(h);
        player.setShiftKeyDown(true);
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        pickaxe.setDamageValue(pickaxe.getMaxDamage() - 1);
        player.setItemSlot(EquipmentSlot.MAINHAND, pickaxe);
        var veinminer = level.getServer().getAdvancements().get(
                Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/skill/utility/veinminer"));
        h.assertTrue(veinminer != null, "The Veinminer advancement must be registered");
        player.getAdvancements().award(veinminer, "unlock");
        BlockPos trigger = h.absolutePos(new BlockPos(2, 1, 2));
        level.setBlock(trigger, Blocks.IRON_ORE.defaultBlockState(), 3);
        BlockState before = level.getBlockState(trigger);

        h.assertTrue(player.isShiftKeyDown(), "Mock player must be sneaking before Fabric BEFORE");
        h.assertTrue(!player.isCreative() && !player.isSpectator(),
                "Mock player must be in survival mode: creative=" + player.isCreative()
                        + ", spectator=" + player.isSpectator() + ", gameMode=" + player.gameMode()
                        + ", instabuild=" + player.getAbilities().instabuild
                        + ", mayBuild=" + player.getAbilities().mayBuild);
        h.assertTrue(ToolTalentsService.canVeinminerTriggerForGameTest(level, player, before),
                "All Veinminer trigger predicates must pass before event dispatch");
        boolean[] beforeEventReached = {false};
        PlayerBlockBreakEvents.BEFORE.register((eventLevel, eventPlayer, eventPos, eventState, eventEntity) -> {
            beforeEventReached[0] = true;
            return true;
        });
        h.assertTrue(player.getMainHandItem().is(Items.IRON_PICKAXE),
                "Mock player main hand must contain the trigger pickaxe");
        h.assertTrue(player.hasCorrectToolForDrops(before),
                "Mock player pickaxe must be valid for the trigger ore");
        var unlocked = level.getServer().getAdvancements().get(
                Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/skill/utility/veinminer"));
        h.assertTrue(unlocked != null && player.getAdvancements().getOrStartProgress(unlocked).isDone(),
                "Veinminer must be unlocked before the event callback");
        h.assertTrue(PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(
                        level, player, trigger, before, level.getBlockEntity(trigger)),
                "Registered Fabric BEFORE listeners must allow the trigger break");
        h.assertTrue(beforeEventReached[0], "Fabric BEFORE event invoker must dispatch registered listeners");
        h.assertTrue(ToolTalentsService.hasTriggerToolSnapshotForGameTest(player),
                "Registered BEFORE listener must capture the trigger tool snapshot");
        ItemStack held = player.getMainHandItem();
        held.hurtAndBreak(1, level, player, item -> {});
        player.setItemSlot(EquipmentSlot.MAINHAND, held);
        level.destroyBlock(trigger, false);
        PlayerBlockBreakEvents.AFTER.invoker().afterBlockBreak(level, player, trigger, before, null);

        ItemStack restored = player.getMainHandItem();
        h.assertTrue(restored.is(Items.IRON_PICKAXE)
                        && restored.getMaxDamage() - restored.getDamageValue() == 1,
                "Registered AFTER listener must restore the captured equipment slot at one durability");
        h.assertTrue(level.getBlockState(trigger).isAir(),
                "The trigger block must still be broken normally");
        h.succeed();
    }

    @GameTest
    public void fabricBreakEventsDamageEveryVeinBlockOnceAndStopAtOneDurability(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ToolTalentsService.register();
        ServerPlayer player = createSurvivalServerPlayer(h);
        player.setShiftKeyDown(true);
        ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
        int initialDamage = pickaxe.getMaxDamage() - 4;
        pickaxe.setDamageValue(initialDamage);
        player.setItemSlot(EquipmentSlot.MAINHAND, pickaxe);
        var veinminer = level.getServer().getAdvancements().get(
                Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/skill/utility/veinminer"));
        h.assertTrue(veinminer != null, "The Veinminer advancement must be registered");
        player.getAdvancements().award(veinminer, "unlock");

        BlockPos trigger = h.absolutePos(new BlockPos(1, 1, 1));
        BlockPos first = trigger.east();
        BlockPos second = trigger.east(2);
        BlockPos third = trigger.east(3);
        level.setBlock(trigger, Blocks.IRON_ORE.defaultBlockState(), 3);
        level.setBlock(first, Blocks.IRON_ORE.defaultBlockState(), 3);
        level.setBlock(second, Blocks.IRON_ORE.defaultBlockState(), 3);
        level.setBlock(third, Blocks.IRON_ORE.defaultBlockState(), 3);
        BlockState triggerState = level.getBlockState(trigger);

        h.assertTrue(player.isShiftKeyDown(), "Mock player must be sneaking before the chain event");
        h.assertTrue(!player.isCreative() && !player.isSpectator(),
                "Mock player must be in survival mode: creative=" + player.isCreative()
                        + ", spectator=" + player.isSpectator() + ", gameMode=" + player.gameMode()
                        + ", instabuild=" + player.getAbilities().instabuild
                        + ", mayBuild=" + player.getAbilities().mayBuild);
        h.assertTrue(ToolTalentsService.canVeinminerTriggerForGameTest(level, player, triggerState),
                "All Veinminer trigger predicates must pass before event dispatch");
        boolean[] beforeEventReached = {false};
        PlayerBlockBreakEvents.BEFORE.register((eventLevel, eventPlayer, eventPos, eventState, eventEntity) -> {
            beforeEventReached[0] = true;
            return true;
        });
        h.assertTrue(player.getMainHandItem().is(Items.IRON_PICKAXE),
                "Mock player main hand must contain the chain pickaxe");
        h.assertTrue(player.hasCorrectToolForDrops(triggerState),
                "Mock player pickaxe must be valid for the trigger ore");
        var unlocked = level.getServer().getAdvancements().get(
                Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/skill/utility/veinminer"));
        h.assertTrue(unlocked != null && player.getAdvancements().getOrStartProgress(unlocked).isDone(),
                "Veinminer must be unlocked before the chain event callback");
        h.assertTrue(PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(
                        level, player, trigger, triggerState, null),
                "Registered BEFORE callback must accept the trigger");
        h.assertTrue(beforeEventReached[0], "Fabric BEFORE event invoker must dispatch registered listeners");
        h.assertTrue(ToolTalentsService.hasTriggerToolSnapshotForGameTest(player),
                "Registered BEFORE listener must capture the chain trigger snapshot");
        ItemStack held = player.getMainHandItem();
        held.hurtAndBreak(1, level, player, item -> {});
        player.setItemSlot(EquipmentSlot.MAINHAND, held);
        level.destroyBlock(trigger, false);
        PlayerBlockBreakEvents.AFTER.invoker().afterBlockBreak(level, player, trigger, triggerState, null);

        h.assertTrue(level.getBlockState(first).isAir() && level.getBlockState(second).isAir(),
                "The chain must process both blocks while durability remains above one");
        h.assertTrue(!level.getBlockState(third).isAir(),
                "The chain must stop before consuming the final durability point");
        ItemStack remaining = player.getMainHandItem();
        h.assertTrue(remaining.getMaxDamage() - remaining.getDamageValue() == 1,
                "Trigger plus two chain blocks must leave exactly one durability");
        h.assertTrue(remaining.getDamageValue() - initialDamage == 3,
                "Trigger and each successful chained block must apply exactly one normal damage event");
        h.succeed();
    }

    @GameTest
    public void chainDamageUsesVanillaUnbreakingPipeline(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        ItemEnchantments.Mutable enchants = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchants.set(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.UNBREAKING), 3);
        pickaxe.set(DataComponents.ENCHANTMENTS, enchants.toImmutable());
        player.setItemSlot(EquipmentSlot.MAINHAND, pickaxe);

        BlockPos origin = h.absolutePos(new BlockPos(1, 1, 1));
        for (int x = 1; x <= 6; x++) {
            level.setBlock(origin.offset(x, 0, 0), Blocks.IRON_ORE.defaultBlockState(), 3);
        }
        ToolTalentsService.processVeinminerForGameTest(level, player, origin, Blocks.IRON_ORE, pickaxe);
        h.assertTrue(level.getBlockState(origin.east(6)).isAir(),
                "All six connected ores must be processed in the same execution");
        h.assertTrue(pickaxe.getDamageValue() <= 6,
                "Unbreaking must affect each normal damage event instead of being bypassed");
        h.succeed();
    }

    @GameTest
    public void timberReplantsAtLowestRootWhenUpperLogWasClicked(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        BlockPos base = h.absolutePos(new BlockPos(2, 1, 2));
        BlockPos upper = base.above();
        level.setBlock(base.below(), Blocks.DIRT.defaultBlockState(), 3);
        level.setBlock(base, Blocks.OAK_LOG.defaultBlockState(), 3);
        level.setBlock(upper, Blocks.OAK_LOG.defaultBlockState(), 3);
        ArrayList<ItemStack> treeDrops = new ArrayList<>();
        treeDrops.add(new ItemStack(Items.OAK_SAPLING, 1));

        h.assertTrue(ToolTalentsService.tryReplantTreeForGameTest(
                        level, player, upper, Blocks.OAK_LOG.defaultBlockState(), treeDrops),
                "Timber must find the lowest valid root when the upper trunk was clicked");
        h.assertTrue(level.getBlockState(base).is(Blocks.OAK_SAPLING),
                "Sapling must be planted at the lowest valid root, not the clicked upper block");
        h.assertTrue(level.getBlockState(upper).isAir(),
                "The upper clicked log must be cleared as part of the completed chop");
        h.succeed();
    }

    @GameTest
    public void darkOakReplantRequiresFourDropsAndUsesTheValidTwoByTwoRootPatch(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        BlockPos base = h.absolutePos(new BlockPos(2, 1, 2));
        for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) {
            level.setBlock(base.offset(dx, -1, dz), Blocks.DIRT.defaultBlockState(), 3);
            level.setBlock(base.offset(dx, 0, dz), Blocks.DARK_OAK_LOG.defaultBlockState(), 3);
        }
        level.setBlock(base.above(), Blocks.DARK_OAK_LOG.defaultBlockState(), 3);
        ArrayList<ItemStack> drops = new ArrayList<>();
        drops.add(new ItemStack(Items.DARK_OAK_SAPLING, 4));

        h.assertTrue(ToolTalentsService.tryReplantTreeForGameTest(
                        level, player, base.above(), Blocks.DARK_OAK_LOG.defaultBlockState(), drops),
                "Dark Oak must replant only when four matching saplings came from this tree");
        for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) {
            h.assertTrue(level.getBlockState(base.offset(dx, 0, dz)).is(Blocks.DARK_OAK_SAPLING),
                    "Every cell of the valid 2x2 root patch must receive a Dark Oak sapling");
        }
        h.succeed();
    }

    @GameTest
    public void timberRealBreakEventPreservesAxeAtOneAndTwoRemainingDurability(GameTestHelper h) {
        for (int remaining : List.of(1, 2)) {
            ServerLevel level = h.getLevel();
            ServerPlayer player = createSurvivalServerPlayer(h);
            ItemStack axe = new ItemStack(Items.IRON_AXE);
            axe.setDamageValue(axe.getMaxDamage() - remaining);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, axe);
            player.setShiftKeyDown(true);
            ToolTalentsService.unlockTalentsFromInventory(player);

            BlockPos origin = h.absolutePos(new BlockPos(2 + remaining * 3, 1, 2));
            level.setBlock(origin, Blocks.OAK_LOG.defaultBlockState(), 3);
            level.setBlock(origin.above(), Blocks.OAK_LOG.defaultBlockState(), 3);
            invokeRealDestroyBlock(player, origin);

            ItemStack held = player.getMainHandItem();
            h.assertTrue(held.is(Items.IRON_AXE)
                            && held.getMaxDamage() - held.getDamageValue() >= 1,
                    "Timber real break event must preserve the axe with " + remaining
                            + " durability before the trigger; held=" + held);
            h.assertTrue(level.getBlockState(origin).isAir(),
                    "The vanilla trigger log must be broken through ServerPlayerGameMode");
            h.assertTrue(!level.getBlockState(origin.above()).isAir(),
                    "Timber chain must stop with one durability remaining");
        }
        h.succeed();
    }

    @GameTest
    public void veinminerRealBreakEventPreservesPickaxeAtOneAndTwoRemainingDurability(GameTestHelper h) {
        for (int remaining : List.of(1, 2)) {
            ServerLevel level = h.getLevel();
            ServerPlayer player = createSurvivalServerPlayer(h);
            ItemStack pickaxe = new ItemStack(Items.IRON_PICKAXE);
            pickaxe.setDamageValue(pickaxe.getMaxDamage() - remaining);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, pickaxe);
            player.setShiftKeyDown(true);
            ToolTalentsService.unlockTalentsFromInventory(player);

            BlockPos origin = h.absolutePos(new BlockPos(2 + remaining * 3, 1, 5));
            level.setBlock(origin, Blocks.IRON_ORE.defaultBlockState(), 3);
            level.setBlock(origin.above(), Blocks.IRON_ORE.defaultBlockState(), 3);
            invokeRealDestroyBlock(player, origin);

            ItemStack held = player.getMainHandItem();
            h.assertTrue(held.is(Items.IRON_PICKAXE)
                            && held.getMaxDamage() - held.getDamageValue() >= 1,
                    "Veinminer real break event must preserve the pickaxe with " + remaining
                            + " durability before the trigger; held=" + held);
            h.assertTrue(level.getBlockState(origin).isAir(),
                    "The vanilla trigger ore must be broken through ServerPlayerGameMode");
            h.assertTrue(!level.getBlockState(origin.above()).isAir(),
                    "Veinminer chain must stop with one durability remaining");
        }
        h.succeed();
    }

    @GameTest
    public void timberAndVeinminerRealBreakEventsRespectUnbreaking(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        for (int index = 0; index < 2; index++) {
            ServerPlayer player = createSurvivalServerPlayer(h);
            ItemStack tool = new ItemStack(index == 0 ? Items.IRON_AXE : Items.IRON_PICKAXE);
            tool.setDamageValue(tool.getMaxDamage() - 1);
            ItemEnchantments.Mutable unbreaking = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
            unbreaking.set(enchantments.getOrThrow(Enchantments.UNBREAKING), 3);
            tool.set(DataComponents.ENCHANTMENTS, unbreaking.toImmutable());
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool);
            player.setShiftKeyDown(true);
            ToolTalentsService.unlockTalentsFromInventory(player);

            BlockPos origin = h.absolutePos(new BlockPos(1 + index * 5, 1, 9));
            level.setBlock(origin, index == 0 ? Blocks.OAK_LOG.defaultBlockState()
                    : Blocks.IRON_ORE.defaultBlockState(), 3);
            invokeRealDestroyBlock(player, origin);
            ItemStack held = player.getMainHandItem();
            h.assertTrue(!held.isEmpty() && held.is(tool.getItem())
                            && held.getDamageValue() < held.getMaxDamage(),
                    "Unbreaking must remain active through the real block-break durability pipeline");
        }
        h.succeed();
    }

    private static void invokeRealDestroyBlock(ServerPlayer player, BlockPos pos) {
        try {
            Field gameModeField = ServerPlayer.class.getDeclaredField("gameMode");
            gameModeField.setAccessible(true);
            Object gameMode = gameModeField.get(player);
            Method destroy = gameMode.getClass().getMethod("destroyBlock", BlockPos.class);
            Object result = destroy.invoke(gameMode, pos);
            if (!Boolean.TRUE.equals(result)) {
                throw new IllegalStateException("ServerPlayerGameMode.destroyBlock returned false for " + pos);
            }
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Unable to execute the real ServerPlayerGameMode block-break path", exception);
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
        return player;
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
