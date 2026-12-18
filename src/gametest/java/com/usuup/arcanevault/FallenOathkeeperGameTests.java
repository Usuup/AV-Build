package com.usuup.arcanevault;

import java.lang.reflect.Method;
import java.util.UUID;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.component.CustomData;

/** Runtime regression coverage for the Stage 3 duel gate, trial restoration and boss foundation. */
public final class FallenOathkeeperGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void stage3GateRequiresSameWeaponUuidAndAllFiveQuests(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        UUID weaponId = UUID.randomUUID();
        OathboundSavedData registry = OathboundSavedData.get(player.level().getServer());
        registry.registerWeapon(weaponId, "sword", player.level().getGameTime());
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        CustomData.update(DataComponents.CUSTOM_DATA, sword, tag -> {
            tag.putBoolean(OathboundService.WEAPON_MARKER, true);
            tag.putString(OathboundService.WEAPON_UUID, weaponId.toString());
            tag.putString(OathboundService.WEAPON_STATE, "unawakened");
        });
        player.getInventory().setItem(0, sword);
        helper.assertTrue(!OathboundQuestService.canUnlockStage3(player, sword),
                "An incomplete UUID-bound quest record must not pass the Stage 3 gate.");
        registry.addQuestProgress(weaponId, OathboundSavedData.Quest.DEFENDER, 5);
        registry.addQuestProgress(weaponId, OathboundSavedData.Quest.SLAYER, 500);
        registry.addQuestProgress(weaponId, OathboundSavedData.Quest.SHIELD, 100);
        registry.addQuestProgress(weaponId, OathboundSavedData.Quest.GUARDIAN, 100);
        registry.addQuestProgress(weaponId, OathboundSavedData.Quest.CURE, 50);
        helper.assertTrue(OathboundQuestService.canUnlockStage3(player, sword),
                "All five completed quests on the same registered sword UUID must unlock Stage 3.");
        helper.succeed();
    }

    @GameTest
    public void trialOathstrikeRestoresOriginalLevelAndIgnoresOtherUuid(GameTestHelper helper) {
        var level = helper.getLevel();
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        UUID weapon = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        Holder<net.minecraft.world.item.enchantment.Enchantment> oathstrike =
                level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
        ItemEnchantments.Mutable ench = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        ench.set(oathstrike, 5);
        sword.set(DataComponents.ENCHANTMENTS, ench.toImmutable());
        CustomData.update(DataComponents.CUSTOM_DATA, sword, tag -> {
            tag.putBoolean("TrialOathstrike", true);
            tag.putString("TrialOathstrikeWeapon", weapon.toString());
            tag.putInt("TrialOathstrikeOriginal", 2);
        });
        OathkeeperStage3Service.restoreTrialStackForGameTest(sword, level, other);
        helper.assertTrue(OathkeeperStage3Service.isTrialStackForGameTest(sword),
                "A mismatched weapon UUID must not remove the temporary trial marker.");
        OathkeeperStage3Service.restoreTrialStackForGameTest(sword, level, weapon);
        helper.assertTrue(!OathkeeperStage3Service.isTrialStackForGameTest(sword),
                "The matching weapon must have its temporary trial marker removed.");
        helper.assertTrue(OathstrikeEnchantment.getLevel(sword) == 2,
                "Restoration must return the original Oathstrike II level, not erase it.");
        helper.succeed();
    }

    @GameTest
    public void adaptiveCounterUsesApprovedThresholdsAndFiveWeaponFamilies(GameTestHelper helper) {
        helper.assertTrue(OathkeeperStage3Service.weaponCountForGameTest() == 5,
                "The boss must expose five distinct weapon loadouts.");
        helper.assertTrue(OathkeeperStage3Service.skillCountForGameTest() == 15,
                "The boss must expose fifteen weapon skills.");
        helper.assertTrue(OathkeeperStage3Service.chooseAdaptiveWeaponForGameTest(2, false, 0, false).equals("AXE"),
                "Two shield blocks select Axe.");
        helper.assertTrue(OathkeeperStage3Service.chooseAdaptiveWeaponForGameTest(0, true, 0, false).equals("CROSSBOW"),
                "Ranged distance or bow use selects Crossbow.");
        helper.assertTrue(OathkeeperStage3Service.chooseAdaptiveWeaponForGameTest(0, false, 4, false).equals("SHIELD"),
                "Four attacks in the rolling window select Shield.");
        helper.assertTrue(OathkeeperStage3Service.chooseAdaptiveWeaponForGameTest(0, false, 0, true).equals("HOE"),
                "Four seconds of near-stationary behavior selects Hoe.");
        helper.assertTrue(OathkeeperStage3Service.chooseAdaptiveWeaponForGameTest(0, false, 0, false).equals("SWORD"),
                "Balanced behavior defaults to Sword.");
        helper.succeed();
    }

    @GameTest
    public void fallenOathkeeperSpawnsAsThreeHundredHealthArmoredSkeleton(GameTestHelper helper) {
        ServerPlayer challenger = helper.makeMockServerPlayerInLevel();
        Skeleton boss = OathkeeperStage3Service.spawnBossForGameTest(helper.getLevel(), challenger);
        helper.assertTrue(boss != null && boss.isAlive(), "The Fallen Oathkeeper must spawn successfully.");
        helper.assertTrue(Math.abs(boss.getMaxHealth() - 300.0F) < 0.01F,
                "The boss must have 300 maximum health.");
        helper.assertTrue(Math.abs(boss.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE) - 0.7D) < 0.001D,
                "The boss must have 0.7 knockback resistance.");
        helper.assertTrue(boss.getItemBySlot(EquipmentSlot.HEAD).is(Items.NETHERITE_HELMET)
                        && boss.getItemBySlot(EquipmentSlot.CHEST).is(Items.NETHERITE_CHESTPLATE)
                        && boss.getItemBySlot(EquipmentSlot.LEGS).is(Items.NETHERITE_LEGGINGS)
                        && boss.getItemBySlot(EquipmentSlot.FEET).is(Items.NETHERITE_BOOTS),
                "The boss must wear a full Netherite armor set.");
        helper.assertTrue(!OathkeeperStage3Service.phaseTwoForGameTest(151.0F)
                        && OathkeeperStage3Service.phaseTwoForGameTest(150.0F),
                "Phase 2 begins at or below 50 percent health.");
        OathkeeperStage3Service.cleanupBossForGameTest(boss);
        helper.succeed();
    }

    @GameTest
    public void sigilClaimIsIdempotent(GameTestHelper helper) {
        OathkeeperStage3SavedData data = OathkeeperStage3SavedData.get(helper.getLevel().getServer());
        UUID weapon = UUID.randomUUID();
        helper.assertTrue(data.claimSigil(weapon), "The first victory may claim its sigil.");
        helper.assertTrue(!data.claimSigil(weapon), "The same sword UUID must never claim a second sigil.");
        helper.succeed();
    }

    @GameTest
    public void adminQuestCompleteCommandInitializesHeldSwordAndFillsAllFiveQuests(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sword);
        int result = executeQuestCommand(player, "arcanevault quest complete", LevelBasedPermissionSet.GAMEMASTER);
        helper.assertTrue(result > 0, "The OP2 quest complete command must execute successfully.");
        UUID weaponId = OathboundService.getWeaponUuid(player.getMainHandItem());
        helper.assertTrue(weaponId != null, "The command must initialize an Oathbound UUID on an unmarked held sword.");
        OathboundSavedData data = OathboundSavedData.get(player.level().getServer());
        OathboundSavedData.QuestProgress progress = data.getQuestProgress(weaponId);
        helper.assertTrue(progress.defenderOfTheRealm() == 5
                        && progress.slayersDuty() == 500
                        && progress.shieldOfTheRealm() == 100
                        && progress.guardianOfTheVillage() == 100
                        && progress.aCureForThePlague() == 50,
                "The command must fill all five Stage 2 quest counters to their exact caps.");
        helper.assertTrue(data.isStage3Ready(weaponId),
                "The completed sword UUID must pass OathboundSavedData.isStage3Ready.");
        helper.succeed();
    }

    @GameTest
    public void questAdminTestingCommandSuiteIsRegisteredAndPermissionGated(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
        var admin = LevelBasedPermissionSet.GAMEMASTER;
        helper.assertTrue(executeQuestCommand(player, "arcanevault quest complete", admin) > 0, "complete command");
        helper.assertTrue(executeQuestCommand(player, "arcanevault quest reset", admin) > 0, "reset command");
        helper.assertTrue(executeQuestCommand(player, "arcanevault quest set defender 5", admin) > 0, "set defender command");
        helper.assertTrue(executeQuestCommand(player, "arcanevault quest add defender 1", admin) > 0, "add defender command");
        helper.assertTrue(executeQuestCommand(player, "arcanevault quest set slayer 500", admin) > 0, "set slayer command");
        helper.assertTrue(executeQuestCommand(player, "arcanevault quest add slayer 1", admin) > 0, "add slayer command");
        helper.assertTrue(executeQuestCommand(player, "arcanevault quest set shield 100", admin) > 0, "set shield command");
        helper.assertTrue(executeQuestCommand(player, "arcanevault quest add shield 1", admin) > 0, "add shield command");
        helper.assertTrue(executeQuestCommand(player, "arcanevault quest set guardian 100", admin) > 0, "set guardian command");
        helper.assertTrue(executeQuestCommand(player, "arcanevault quest add guardian 1", admin) > 0, "add guardian command");
        helper.assertTrue(executeQuestCommand(player, "arcanevault quest set cure 50", admin) > 0, "set cure command");
        helper.assertTrue(executeQuestCommand(player, "arcanevault quest add cure 1", admin) > 0, "add cure command");
        helper.assertTrue(executeQuestCommand(player, "arcanevault quest status", admin) > 0, "status command");
        helper.assertTrue(executeQuestCommand(player, "arcanevault quest ready", admin) > 0, "ready command");
        helper.assertTrue(executeQuestCommand(player, "arcanevault quest complete", admin) > 0, "complete is idempotent");
        boolean denied = isQuestCommandDenied(player, "arcanevault quest reset",
                LevelBasedPermissionSet.forLevel(PermissionLevel.MODERATORS));
        helper.assertTrue(denied, "Quest testing commands must reject permission level 1.");
        helper.succeed();
    }

 
    @GameTest
    public void stage3PortalAnvilRequiresReadyUuidAndMainHandShift(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sword);
        UUID weaponId = OathboundService.initializeOathboundForAdmin(player);
        helper.assertTrue(weaponId != null, "The test sword must receive a registered Oathbound UUID.");
        OathboundSavedData data = OathboundSavedData.get(player.level().getServer());
        helper.assertTrue(data.completeAllQuestProgress(weaponId), "All five Stage 2 quests must be completable.");
        BlockPos anvil = player.blockPosition().offset(1, 0, 0);
        player.level().setBlock(anvil, net.minecraft.world.level.block.Blocks.ANVIL.defaultBlockState(), 3);
        player.setShiftKeyDown(true);
        helper.assertTrue(OathkeeperStage3Service.isStage3AnvilInteractionForGameTest(
                        player, net.minecraft.world.InteractionHand.MAIN_HAND, anvil),
                "A ready Oathbound sword with Shift + main-hand Anvil interaction must select the Stage 3 portal.");
        helper.assertTrue(!OathkeeperStage3Service.isStage3AnvilInteractionForGameTest(
                        player, net.minecraft.world.InteractionHand.OFF_HAND, anvil),
                "Offhand interaction must not trigger the Stage 3 portal.");
        player.setShiftKeyDown(false);
        helper.assertTrue(!OathkeeperStage3Service.isStage3AnvilInteractionForGameTest(
                        player, net.minecraft.world.InteractionHand.MAIN_HAND, anvil),
                "A non-sneaking interaction must not trigger the Stage 3 portal.");
        helper.succeed();
    }

    @GameTest
    public void arenaConfirmFallbackFindsNearbyAnvilAndExecutesCommand(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
        UUID weaponId = OathboundService.initializeOathboundForAdmin(player);
        helper.assertTrue(weaponId != null, "The fallback test sword must receive a registered Oathbound UUID.");
        OathboundSavedData.get(player.level().getServer()).completeAllQuestProgress(weaponId);
        BlockPos anvil = player.blockPosition().offset(5, 0, 0);
        player.level().setBlock(anvil, net.minecraft.world.level.block.Blocks.CHIPPED_ANVIL.defaultBlockState(), 3);
        helper.assertTrue(OathkeeperStage3Service.hasNearbyAnvilForGameTest(player),
                "The confirm command fallback must accept an Anvil at the five-block radius.");
        int result = executeArenaConfirm(player);
        helper.assertTrue(result == 1,
                "The arena confirm command must start the duel even when no click callback was used.");
        helper.assertTrue(OathkeeperStage3SavedData.get(player.level().getServer()).get(player.getUUID()) != null,
                "The fallback command must persist an active duel record.");
        OathkeeperStage3Service.onDisconnect(player);
        helper.succeed();
    }

    @GameTest
    public void stage3EncounterTickRemainsStableAcrossTwoHundredTicks(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ServerLevel arena = player.level().getServer().getLevel(VoidArenaDimensions.VOID_ARENA);
        helper.assertTrue(arena != null, "The Void Arena dimension must be registered for the encounter tick test.");
        if (arena == null) return;
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sword);
        UUID weaponId = OathboundService.initializeOathboundForAdmin(player);
        helper.assertTrue(weaponId != null, "The encounter test sword must have a registered Oathbound UUID.");
        OathboundSavedData.get(player.level().getServer()).completeAllQuestProgress(weaponId);
        player.teleportTo(arena, 0.5D, 65.0D, 22.0D, java.util.Set.of(), 180.0F, 0.0F, true);

        OathkeeperStage3SavedData data = OathkeeperStage3SavedData.get(player.level().getServer());
        OathkeeperStage3SavedData.DuelRecord record = new OathkeeperStage3SavedData.DuelRecord(
                player.getUUID().toString(), weaponId.toString(),
                VoidArenaDimensions.VOID_ARENA.identifier().toString(),
                0.5D, 65.0D, 22.0D, 180.0F, 0.0F, 0, "", false);
        Skeleton boss = OathkeeperStage3Service.spawnBoss(arena, player, record);
        helper.assertTrue(boss != null, "The encounter boss must spawn before the repeated tick test.");
        if (boss == null) return;
        data.put(record.withBoss(boss.getUUID()));
        long startTime = arena.getGameTime();
        helper.runAtTickTime(200, () -> {
            helper.assertTrue(arena.getGameTime() >= startTime + 200,
                    "The arena must advance through the complete 200-tick stability window.");
            helper.assertTrue(boss.isAlive(),
                    "The active encounter boss must remain alive after repeated server ticks.");
            OathkeeperStage3Service.onDisconnect(player);
            helper.succeed();
        });
    }

    private static int executeArenaConfirm(ServerPlayer player) {
        try {
            return player.level().getServer().getCommands().getDispatcher().execute(
                    "arcanevault arena confirm", player.createCommandSourceStack());
        } catch (CommandSyntaxException exception) {
            throw new AssertionError("Arena confirm fallback command failed.", exception);
        }
    }

    private static int executeQuestCommand(ServerPlayer player, String command, LevelBasedPermissionSet permissions) {
        try {
            return player.level().getServer().getCommands().getDispatcher().execute(
                    command, player.createCommandSourceStack().withPermission(permissions));
        } catch (CommandSyntaxException exception) {
            throw new AssertionError("Quest test command failed: " + command, exception);
        }
    }

    private static boolean isQuestCommandDenied(ServerPlayer player, String command, LevelBasedPermissionSet permissions) {
        try {
            player.level().getServer().getCommands().getDispatcher().execute(
                    command, player.createCommandSourceStack().withPermission(permissions));
            return false;
        } catch (CommandSyntaxException expected) {
            return true;
        }
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
