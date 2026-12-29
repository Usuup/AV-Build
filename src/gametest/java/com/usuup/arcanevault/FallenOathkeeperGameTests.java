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
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** Runtime regression coverage for the Stage 3 duel gate, trial restoration and boss foundation. */
public final class FallenOathkeeperGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void stage3SavedDataNullServerIsSafe(GameTestHelper helper) {
        helper.assertTrue(OathkeeperStage3SavedData.get((net.minecraft.server.MinecraftServer) null) == null,
                "A null server (including client-side call paths) must not access overworld SavedData.");
        helper.assertTrue(OathstrikeSavedData.get((net.minecraft.server.MinecraftServer) null) == null,
                "Oathstrike SavedData must also reject an absent server context safely.");
        Skeleton ordinarySkeleton = EntityTypes.SKELETON.create(helper.getLevel(), EntitySpawnReason.EVENT);
        helper.assertTrue(ordinarySkeleton != null, "A server-side Skeleton must be created for death regression coverage.");
        ordinarySkeleton.setPos(0.5D, 65.0D, 0.5D);
        helper.getLevel().addFreshEntity(ordinarySkeleton);
        helper.assertTrue(!OathkeeperStage3Service.interceptBossDeathForSamsara(ordinarySkeleton),
                "An ordinary server Skeleton must not enter the boss Samsara path.");
        ordinarySkeleton.hurt(helper.getLevel().damageSources().generic(), 1000.0F);
        helper.succeed();
    }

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
        helper.assertTrue(OathkeeperStage3Service.weaponCountForGameTest() == 4,
                "The boss must expose four distinct MAIN_HAND weapon loadouts.");
        helper.assertTrue(OathkeeperStage3Service.skillCountForGameTest() == 22,
                "The boss must expose sixteen weapon skills plus its six named combo skills.");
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
        helper.assertTrue(OathkeeperStage3Service.countEGappleForGameTest(challenger) == 20,
                "Phase 1 must supply exactly 20 custom-named E'Gapple to the challenger.");
        helper.assertTrue(Math.abs(boss.getMaxHealth() - 300.0F) < 0.01F,
                "The boss must have 300 maximum health.");
        helper.assertTrue(Math.abs(boss.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE) - 0.7D) < 0.001D,
                "The boss must have 0.7 knockback resistance.");
        helper.assertTrue(boss.getItemBySlot(EquipmentSlot.HEAD).is(Items.NETHERITE_HELMET)
                        && boss.getItemBySlot(EquipmentSlot.CHEST).is(Items.NETHERITE_CHESTPLATE)
                        && boss.getItemBySlot(EquipmentSlot.LEGS).is(Items.NETHERITE_LEGGINGS)
                        && boss.getItemBySlot(EquipmentSlot.FEET).is(Items.NETHERITE_BOOTS),
                "The boss must wear a full Netherite armor set.");
        helper.assertTrue(!OathkeeperStage3Service.phaseTwoForGameTest(1.0F)
                        && OathkeeperStage3Service.phaseTwoForGameTest(0.0F),
                "Phase 2 begins only after the complete Phase 1 health pool is depleted.");
        OathkeeperStage3Service.cleanupBossForGameTest(boss);
        helper.succeed();
    }

    @GameTest
    public void fallenOathkeeperSuppliesTwentyEGappleAtPhaseTwo(GameTestHelper helper) {
        ServerPlayer target = helper.makeMockServerPlayerInLevel();
        Skeleton boss = OathkeeperStage3Service.spawnBossForGameTest(helper.getLevel(), target);
        helper.assertTrue(boss != null && OathkeeperStage3Service.countEGappleForGameTest(target) == 20,
                "Phase 1 must grant the first 20 E'Gapple.");
        OathkeeperStage3Service.triggerPhaseTwoForGameTest(boss);
        helper.assertTrue(OathkeeperStage3Service.countEGappleForGameTest(target) == 40,
                "Entering Phase 2 must grant another 20 E'Gapple exactly once.");
        OathkeeperStage3Service.triggerPhaseTwoForGameTest(boss);
        helper.assertTrue(OathkeeperStage3Service.countEGappleForGameTest(target) == 40,
                "Repeated phase transition calls must not duplicate Phase 2 supplies.");
        OathkeeperStage3Service.cleanupBossForGameTest(boss);
        helper.succeed();
    }

    @GameTest
    public void oathkeeperVictoryAwardsOneHundredLevelsAndFiveHundredKarshaOnce(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        UUID bossId = UUID.randomUUID();
        KarshaSavedData data = KarshaSavedData.get(player.level().getServer());
        helper.assertTrue(data.getBalance(player.getUUID()) == 0L, "A new player starts with zero Karsha.");
        OathkeeperStage3Service.awardVictoryRewardsForGameTest(player, bossId);
        helper.assertTrue(player.experienceLevel == 100,
                "The final Oathkeeper victory must grant exactly 100 XP levels.");
        helper.assertTrue(data.getBalance(player.getUUID()) == 500L,
                "The final Oathkeeper victory must grant exactly 500 Karsha.");
        helper.assertTrue(countInventoryItem(player, Items.DIAMOND) == 30
                        && countInventoryItem(player, Items.GOLD_BLOCK) == 30
                        && countInventoryItem(player, Items.TOTEM_OF_UNDYING) == 10,
                "The final boss must also grant 30 Diamonds, 30 Gold Blocks, and 10 Totems.");
        OathkeeperStage3Service.awardVictoryRewardsForGameTest(player, bossId);
        helper.assertTrue(player.experienceLevel == 100 && data.getBalance(player.getUUID()) == 500L
                        && countInventoryItem(player, Items.DIAMOND) == 30
                        && countInventoryItem(player, Items.GOLD_BLOCK) == 30
                        && countInventoryItem(player, Items.TOTEM_OF_UNDYING) == 10,
                "The same boss victory reward, including item loot, must be idempotent.");
        helper.succeed();
    }

    @GameTest
    public void karshaBalanceCommandIsAvailableToPlayersAndAdminEditsAreOpTwo(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            int status = player.level().getServer().getCommands().getDispatcher().execute(
                    "arcanevault karsha", player.createCommandSourceStack());
            helper.assertTrue(status > 0, "Every player must be able to query /arcanevault karsha.");
        } catch (CommandSyntaxException exception) {
            throw new AssertionError("Karsha balance command failed.", exception);
        }
        helper.assertTrue(executeQuestCommand(player, "arcanevault karsha add @s 250",
                        LevelBasedPermissionSet.GAMEMASTER) > 0,
                "OP level 2 must be able to add Karsha.");
        helper.assertTrue(KarshaSavedData.get(player.level().getServer()).getBalance(player.getUUID()) == 250L,
                "The add command must persist the selected player's balance.");
        helper.assertTrue(executeQuestCommand(player, "arcanevault karsha set @s 500",
                        LevelBasedPermissionSet.GAMEMASTER) > 0,
                "OP level 2 must be able to set Karsha.");
        helper.assertTrue(KarshaSavedData.get(player.level().getServer()).getBalance(player.getUUID()) == 500L,
                "The set command must persist the selected player's balance.");
        helper.assertTrue(isQuestCommandDenied(player, "arcanevault karsha add @s 1",
                        LevelBasedPermissionSet.forLevel(PermissionLevel.MODERATORS)),
                "OP level 1 must not be able to use Karsha admin commands.");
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
        helper.assertTrue(data.isWeaponOwnedBy(player.getUUID(), OathboundSavedData.WeaponCategory.SWORD, weaponId),
                "Stage 2 quest completion must remain bound to the forging player's Sword category UUID.");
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
        helper.assertTrue(isQuestCommandDenied(player, "arcanevault oathbound reset",
                        LevelBasedPermissionSet.forLevel(PermissionLevel.MODERATORS)),
                "Oathbound forge reset must also reject permission level 1.");
        helper.succeed();
    }

 
    @GameTest
    public void stage3OathboundGateRequiresReadyUuidAndRegisteredOwner(GameTestHelper helper) {
        ServerPlayer player=helper.makeMockServerPlayerInLevel();
        ItemStack sword=new ItemStack(Items.DIAMOND_SWORD);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,sword);
        UUID weaponId=OathboundService.initializeOathboundForAdmin(player);
        helper.assertTrue(weaponId!=null,"The test sword must receive a registered Oathbound UUID.");
        OathboundSavedData.get(player.level().getServer()).completeAllQuestProgress(weaponId);
        ServerPlayer thief=helper.makeMockServerPlayerInLevel();
        thief.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,sword.copy());
        helper.assertTrue(!OathkeeperStage3Service.canStartGateEntryForGameTest(thief),
                "A copied Oathbound UUID must not let another player activate the Gate.");
        BlockPos gate=player.blockPosition().above();
        player.level().setBlock(gate,Blocks.CRYING_OBSIDIAN.defaultBlockState(),3);
        SanctuarySavedData.get(player.level().getServer()).addSite(new SanctuarySavedData.Site(
                gate.getX(),gate.getY(),gate.getZ(),gate.getX(),gate.getY(),gate.getZ(),
                1,1,1,0x573A6E1L,java.util.List.of(),true,true,true));
        helper.assertTrue(SanctuaryService.isGateAnchorAt(player.level(),gate)
                        && OathkeeperStage3Service.canStartGateEntryForGameTest(player),
                "The physical Gate must accept only the registered owner with all five Stage 2 oaths complete.");
        helper.succeed();
    }

    @GameTest
    public void arenaConfirmationRequiresPlayerToRemainNearTheOathboundGate(GameTestHelper helper) {
        ServerPlayer player=helper.makeMockServerPlayerInLevel();
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.NETHERITE_SWORD));
        UUID weaponId=OathboundService.initializeOathboundForAdmin(player);
        helper.assertTrue(weaponId!=null,"The Gate test sword must receive a registered UUID.");
        OathboundSavedData.get(player.level().getServer()).completeAllQuestProgress(weaponId);
        BlockPos gate=player.blockPosition().above();
        player.level().setBlock(gate,Blocks.CRYING_OBSIDIAN.defaultBlockState(),3);
        SanctuarySavedData.get(player.level().getServer()).addSite(new SanctuarySavedData.Site(
                gate.getX(),gate.getY(),gate.getZ(),gate.getX(),gate.getY(),gate.getZ(),
                1,1,1,0x573A6E2L,java.util.List.of(),true,true,true));
        helper.assertTrue(SanctuaryService.findNearbyGate((ServerLevel)player.level(),player)!=null,
                "A nearby physical Gate must be discoverable for confirmation.");
        player.setPos(player.getX()+20.0D,player.getY(),player.getZ());
        helper.assertTrue(SanctuaryService.findNearbyGate((ServerLevel)player.level(),player)==null,
                "A Gate more than eight blocks away must not remain a valid confirmation target.");
        helper.succeed();
    }

    @GameTest
    public void stage3EncounterControllerCompletesTwoHundredBoundedIterationsWithProjectiles(GameTestHelper helper) {
        ServerLevel arena = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(22.5D, 65.0D, 0.5D);
        player.getAbilities().invulnerable = true;
        Skeleton boss = OathkeeperStage3Service.spawnBossForGameTest(arena, player);
        helper.assertTrue(boss != null && boss.isAlive(),
                "The encounter boss must spawn before the repeated controller tick test.");
        if (boss == null) return;

        for (int i = 0; i < 200; i++) {
            OathkeeperStage3Service.tickEncounterForGameTest(arena, boss.getUUID(), player, i % 10 == 0);
        }
        helper.assertTrue(boss.isAlive(),
                "The active encounter controller must remain stable after 200 bounded iterations and projectile spawns.");
        OathkeeperStage3Service.cleanupBossForGameTest(boss);
        helper.succeed();
    }


    @GameTest
    public void multipleOathboundWeaponsPerTypeHaveIndependentUuidsAndAdminResetWorks(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack first = new ItemStack(Items.DIAMOND_SWORD);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, first);
        UUID firstId = OathboundService.initializeOathboundForAdmin(player);
        helper.assertTrue(firstId != null, "The first Oathbound Sword must forge successfully.");
        player.getInventory().setItem(1, first.copy());

        ItemStack second = new ItemStack(Items.NETHERITE_SWORD);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, second);
        UUID secondId = OathboundService.initializeOathboundForAdmin(player);
        helper.assertTrue(secondId != null && !secondId.equals(firstId),
                "The same player may forge a second Sword with an independent UUID.");
        player.getInventory().setItem(2, second.copy());

        OathboundSavedData registry = OathboundSavedData.get(player.level().getServer());
        helper.assertTrue(registry.isWeaponOwnedBy(player.getUUID(), OathboundSavedData.WeaponCategory.SWORD, firstId)
                        && registry.isWeaponOwnedBy(player.getUUID(), OathboundSavedData.WeaponCategory.SWORD, secondId),
                "Both Sword UUIDs must remain independently registered to the same owner.");
        UUID axeOne = UUID.randomUUID(), axeTwo = UUID.randomUUID();
        helper.assertTrue(registry.registerWeapon(axeOne, OathboundSavedData.WeaponCategory.AXE, player.getUUID(), player.level().getGameTime())
                        && registry.registerWeapon(axeTwo, OathboundSavedData.WeaponCategory.AXE, player.getUUID(), player.level().getGameTime()),
                "Multiple weapons of the same non-Sword category must also be independently registerable.");

        ServerPlayer otherPlayer = helper.makeMockServerPlayerInLevel();
        otherPlayer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        UUID otherPlayerSword = OathboundService.initializeOathboundForAdmin(otherPlayer);
        helper.assertTrue(otherPlayerSword != null && !otherPlayerSword.equals(firstId) && !otherPlayerSword.equals(secondId),
                "Another player may forge their own independent Sword UUID.");

        int reset = executeQuestCommand(player, "arcanevault oathbound reset", LevelBasedPermissionSet.GAMEMASTER);
        helper.assertTrue(reset > 0, "The OP2 oathbound reset command must execute.");
        helper.assertTrue(!registry.hasForgedWeapon(player.getUUID(), OathboundSavedData.WeaponCategory.SWORD)
                        && !registry.hasForgedWeapon(player.getUUID(), OathboundSavedData.WeaponCategory.AXE),
                "Reset must clear every weapon UUID owned by the selected player.");
        helper.assertTrue(registry.isWeaponOwnedBy(otherPlayer.getUUID(), OathboundSavedData.WeaponCategory.SWORD, otherPlayerSword),
                "Resetting one player must not clear another player's forge ownership.");
        helper.assertTrue(OathboundService.getWeaponUuid(player.getInventory().getItem(1)) == null
                        && OathboundService.getWeaponUuid(player.getInventory().getItem(2)) == null,
                "Reset must strip all old registered identities from the player's inventory.");
        UUID reforged = OathboundService.initializeOathboundForAdmin(player);
        helper.assertTrue(reforged != null && !reforged.equals(firstId) && !reforged.equals(secondId),
                "After reset, the player may forge another fresh Sword UUID.");
        helper.assertTrue(executeQuestCommand(player, "arcanevault oathbound reset @s", LevelBasedPermissionSet.GAMEMASTER) > 0,
                "The optional [player] argument must resolve an online target.");
        helper.assertTrue(!registry.hasForgedWeapon(player.getUUID(), OathboundSavedData.WeaponCategory.SWORD),
                "The explicit-player reset form must clear the same player's full weapon history.");
        helper.succeed();
    }

    @GameTest
    public void fallenOathkeeperSpawnCleansPreviousBossAndProjectiles(GameTestHelper helper) {
        ServerLevel arena = helper.getLevel();
        ServerPlayer challenger = helper.makeMockServerPlayerInLevel();
        Skeleton first = OathkeeperStage3Service.spawnBossForGameTest(arena, challenger);
        helper.assertTrue(first != null && first.isAlive(), "The first encounter boss must spawn.");
        OathkeeperStage3Service.spawnTestProjectileForGameTest(arena, first, challenger);
        BlockPos farPos = new BlockPos(60, 65, 0);
        arena.getChunkAt(farPos);
        Husk farMob = EntityTypes.HUSK.create(arena, EntitySpawnReason.EVENT);
        boolean farMobAdded = false;
        if (farMob != null) {
            farMob.setPos(farPos.getX() + 0.5D, farPos.getY(), farPos.getZ() + 0.5D);
            farMobAdded = arena.addFreshEntity(farMob);
        }
        helper.assertTrue(farMobAdded, "The cleanup fixture must be successfully added just outside the 98-block arena boundary.");
        helper.assertTrue(OathkeeperStage3Service.countBossArtifactsForGameTest(arena) >= 2,
                "The arena must contain the boss and its projectile before cleanup.");
        Skeleton second = OathkeeperStage3Service.spawnBossForGameTest(arena, challenger);
        helper.assertTrue(second != null && second.isAlive(), "The replacement encounter boss must spawn.");
        helper.assertTrue(first.isRemoved(), "The previous boss must be discarded before a new boss is spawned.");
        helper.assertTrue(farMob == null || farMob.isRemoved(), "Cleanup must remove non-player LivingEntities outside the old arena bounding box.");
        helper.assertTrue(OathkeeperStage3Service.countBossArtifactsForGameTest(arena) == 1,
                "Only the new boss may remain; old projectiles and summon mobs must be gone.");
        OathkeeperStage3Service.cleanupBossForGameTest(second);
        Skeleton idleBoss = OathkeeperStage3Service.spawnBossForGameTest(arena, challenger);
        helper.assertTrue(idleBoss != null, "An idle leftover boss fixture must spawn.");
        if (idleBoss == null) return;
        OathkeeperStage3Service.spawnTestProjectileForGameTest(arena, idleBoss, challenger);
        int idleCleanup = OathkeeperStage3Service.cleanupArenaArtifactsForGameTest(arena);
        helper.assertTrue(idleCleanup >= 2 && OathkeeperStage3Service.countBossArtifactsForGameTest(arena) == 0,
                "Idle-arena cleanup must remove every non-player LivingEntity and projectile across the entire Void Arena dimension.");
        helper.succeed();
    }

    @GameTest
    public void fallenOathkeeperKeepsPreservationFiveThornsFiveShieldInEveryLoadout(GameTestHelper helper) {
        ServerLevel arena = helper.getLevel();
        ServerPlayer challenger = helper.makeMockServerPlayerInLevel();
        Skeleton boss = OathkeeperStage3Service.spawnBossForGameTest(arena, challenger);
        helper.assertTrue(boss != null && boss.getOffhandItem().is(Items.SHIELD),
                "The Fallen Oathkeeper must always spawn with an offhand Shield.");
        if (boss == null) return;
        Holder<Enchantment> thorns = arena.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.THORNS);
        Holder<Enchantment> unbreaking = arena.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING);
        for (String loadout : new String[]{"SWORD", "AXE", "CROSSBOW", "HOE"}) {
            OathkeeperStage3Service.equipBossWeaponForGameTest(arena, boss, loadout);
            ItemStack shield = boss.getOffhandItem();
            helper.assertTrue(shield.is(Items.SHIELD), loadout + " loadout must retain the offhand Shield.");
            helper.assertTrue(PreservationEnchantment.getPreservationLevel(shield) == 0,
                    loadout + " offhand Shield must not carry Preservation.");
            helper.assertTrue(shield.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).getLevel(thorns) == 5,
                    loadout + " offhand Shield must retain Thorns V.");
            helper.assertTrue(shield.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).getLevel(unbreaking) == 5,
                    loadout + " offhand Shield must retain Unbreaking V.");
            helper.assertTrue(!boss.getMainHandItem().is(Items.SHIELD),
                    loadout + " MAIN_HAND must never contain a Shield.");
        }
        OathkeeperStage3Service.equipBossWeaponForGameTest(arena, boss, "SHIELD");
        helper.assertTrue(boss.getMainHandItem().is(Items.NETHERITE_SWORD),
                "Defensive stance must keep a Sword in MAIN_HAND and Shield in OFFHAND.");
        OathkeeperStage3Service.activateBossShieldForGameTest(boss);
        PreservationEnchantment.tickEntity(boss);
        helper.assertTrue(boss.isUsingItem() && boss.getUseItem().is(Items.SHIELD),
                "The boss must actively raise the offhand Shield when guarding.");
        helper.succeed();
    }

    @GameTest
    public void fallenOathkeeperUsesReducedMovementAndNavigationSpeeds(GameTestHelper helper) {
        ServerPlayer challenger = helper.makeMockServerPlayerInLevel();
        Skeleton boss = OathkeeperStage3Service.spawnBossForGameTest(helper.getLevel(), challenger);
        helper.assertTrue(Math.abs(boss.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue() - 0.26D) < 0.0001D,
                "Phase 1 movement speed must be 0.26.");
        helper.assertTrue(OathkeeperStage3Service.movementSpeedForGameTest(false) == 0.26D
                        && OathkeeperStage3Service.navigationSpeedForGameTest(false) == 0.85D,
                "Phase 1 movement/navigation values must be 0.26/0.85.");
        helper.assertTrue(OathkeeperStage3Service.movementSpeedForGameTest(true) == 0.32D
                        && OathkeeperStage3Service.navigationSpeedForGameTest(true) == 0.98D,
                "Phase 2 movement/navigation values must be 0.32/0.98.");
        OathkeeperStage3Service.bossParryAllowsDamageForGameTest(boss, challenger, 300.0F);
        helper.assertTrue(Math.abs(boss.getHealth() - 300.0F) < 0.001F && Math.abs(boss.getMaxHealth() - 300.0F) < 0.001F
                        && Math.abs(boss.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue() - 0.32D) < 0.0001D,
                "Depleting Phase 1 must reset the boss to a fresh 300 HP Phase 2 pool.");
        OathkeeperStage3Service.cleanupBossForGameTest(boss);
        helper.succeed();
    }

    @GameTest
    public void fallenOathkeeperVictoryCountdownIsExactlyOneHundredTicks(GameTestHelper helper) {
        helper.assertTrue(OathkeeperStage3Service.getVictorySequenceDurationTicks() == 100,
                "The victory presentation must last exactly 100 ticks.");
        helper.assertTrue(!OathkeeperStage3Service.isVictorySequenceComplete(100L, 199L),
                "The player must not be returned after only 99 elapsed ticks.");
        helper.assertTrue(OathkeeperStage3Service.isVictorySequenceComplete(100L, 200L),
                "The return transition becomes eligible after exactly 100 elapsed ticks.");
        helper.succeed();
    }

    @GameTest
    public void fallenOathkeeperUsesContextualWeaponSkillsAndApprovedLoadouts(GameTestHelper helper) {
        helper.assertTrue(OathkeeperStage3Service.chooseContextualWeaponForGameTest(
                        9.0D, true, false, false, false, false).equals("CROSSBOW"),
                "Beyond eight blocks with line of sight, the boss selects Crossbow.");
        helper.assertTrue(OathkeeperStage3Service.chooseContextualWeaponForGameTest(
                        9.0D, false, false, false, false, false).equals("SWORD"),
                "Beyond eight blocks without line of sight, the boss selects Sword for a lunge.");
        helper.assertTrue(OathkeeperStage3Service.chooseContextualWeaponForGameTest(
                        6.0D, true, false, false, false, false).equals("CROSSBOW"),
                "At medium range with line of sight, the boss may choose a quick Crossbow attack.");
        helper.assertTrue(OathkeeperStage3Service.chooseContextualWeaponForGameTest(
                        4.6D, true, false, false, false, false).equals("HOE"),
                "At close-medium range, the boss selects Hoe for Reap and pull pressure.");
        helper.assertTrue(OathkeeperStage3Service.chooseContextualWeaponForGameTest(
                        3.0D, true, true, false, false, false).equals("AXE")
                        && OathkeeperStage3Service.chooseContextualWeaponForGameTest(
                        3.0D, true, false, true, false, false).equals("SWORD")
                        && OathkeeperStage3Service.chooseContextualWeaponForGameTest(
                        3.0D, true, false, false, true, false).equals("SWORD")
                        && OathkeeperStage3Service.chooseContextualWeaponForGameTest(
                        3.0D, true, false, false, false, true).equals("SWORD"),
                "Adaptive Counter must still override distance for shield, ranged, pressure, and passive-player responses.");
        helper.assertTrue(OathkeeperStage3Service.chooseAdaptiveWeaponForGameTest(
                        0, false, 0, false, "SWORD", 3).equals("SHIELD")
                        && OathkeeperStage3Service.chooseAdaptiveWeaponForGameTest(
                        0, false, 0, false, "AXE", 3).equals("SHIELD")
                        && OathkeeperStage3Service.chooseAdaptiveWeaponForGameTest(
                        0, false, 0, false, "SHIELD", 3).equals("AXE")
                        && OathkeeperStage3Service.chooseAdaptiveWeaponForGameTest(
                        0, false, 0, false, "CROSSBOW", 3).equals("CROSSBOW")
                        && OathkeeperStage3Service.chooseAdaptiveWeaponForGameTest(
                        0, false, 0, false, "HOE", 3).equals("SWORD"),
                "Adaptive Counter must counter the player's most-used weapon category.");

        helper.assertTrue(OathkeeperStage3Service.chooseSkillForGameTest("SWORD", 8.0D, false, 0).equals("OATHBOUND_DASH")
                        && OathkeeperStage3Service.chooseSkillForGameTest("SWORD", 3.0D, false, 4).equals("TWIN_OATH")
                        && OathkeeperStage3Service.chooseSkillForGameTest("SWORD", 3.0D, false, 0).equals("FALLEN_RETINUE"),
                "Sword skill choice must adapt between Lunge, Combo, and Whirlwind.");
        helper.assertTrue(OathkeeperStage3Service.chooseSkillForGameTest("AXE", 3.0D, true, 0).equals("SHATTER_GUARD")
                        && OathkeeperStage3Service.chooseSkillForGameTest("AXE", 3.0D, false, 0).equals("IRON_CLEAVE")
                        && OathkeeperStage3Service.chooseSkillForGameTest("AXE", 7.0D, false, 0).equals("EARTH_SLAM"),
                "Axe skills must adapt to shields and range.");
        helper.assertTrue(OathkeeperStage3Service.chooseSkillForGameTest("CROSSBOW", 14.0D, false, 0).equals("SCATTER_BOLT")
                        && OathkeeperStage3Service.chooseSkyRainSkillForGameTest(false).equals("SCATTER_BOLT")
                        && OathkeeperStage3Service.chooseSkyRainSkillForGameTest(true).equals("RAIN_ARROW")
                        && OathkeeperStage3Service.chooseSkillForGameTest("CROSSBOW", 10.0D, false, 0).equals("PIERCING_VOLLEY")
                        && OathkeeperStage3Service.chooseSkillForGameTest("CROSSBOW", 6.0D, false, 0).equals("SUPPRESSING_SHOT"),
                "Crossbow skills must select Skyfall, Rapid Fire, or Pinning Bolt by range.");
        helper.assertTrue(OathkeeperStage3Service.chooseSkillForGameTest("SHIELD", 2.0D, false, 4).equals("DEFLECT_STANCE")
                        && OathkeeperStage3Service.chooseSkillForGameTest("SHIELD", 2.0D, false, 0).equals("AEGIS_BASH")
                        && OathkeeperStage3Service.chooseSkillForGameTest("SHIELD", 5.0D, false, 0).equals("OATH_WALL"),
                "Shield skills must respond to pressure and proximity.");
        helper.assertTrue(OathkeeperStage3Service.chooseSkillForGameTest("HOE", 6.0D, false, 0).equals("ZOMBIE_SUMMON")
                        && OathkeeperStage3Service.chooseSkillForGameTest("HOE", 4.5D, false, 0).equals("SKELETON_SUMMON")
                        && OathkeeperStage3Service.chooseSkillForGameTest("HOE", 3.0D, false, 0).equals("UNDEAD_ARMY"),
                "Oathreap must select Zombie Summon, Skeleton Summon, and Undead Army by range.");
        helper.assertTrue(OathkeeperStage3Service.getHoeSummonCooldownForGameTest("ZOMBIE_SUMMON") == 500
                        && OathkeeperStage3Service.getHoeSummonCooldownForGameTest("SKELETON_SUMMON") == 500
                        && OathkeeperStage3Service.getHoeSummonCooldownForGameTest("UNDEAD_ARMY") == 1200,
                "Oathreap summon cooldowns must be 25 seconds, 25 seconds, and 60 seconds.");
        helper.assertTrue(OathkeeperStage3Service.getTelegraphTicksForGameTest() == 20
                        && OathkeeperStage3Service.getNextSkillDelayForGameTest(false, 0) == 28
                        && OathkeeperStage3Service.getNextSkillDelayForGameTest(false, 10) == 36
                        && OathkeeperStage3Service.getNextSkillDelayForGameTest(true, 0) == 16
                        && OathkeeperStage3Service.getNextSkillDelayForGameTest(true, 10) == 24,
                "Heavy attacks retain a 20-tick telegraph with faster Phase 1/2 skill pacing.");

        ServerPlayer distantTarget = helper.makeMockServerPlayerInLevel();
        distantTarget.setPos(12.5D, 65.0D, 0.5D);
        distantTarget.getAbilities().invulnerable = true;
        Skeleton boss = OathkeeperStage3Service.spawnBossForGameTest(helper.getLevel(), distantTarget);
        helper.assertTrue(boss != null, "A live boss must spawn for loadout inspection.");
        if (boss == null) return;
        OathkeeperStage3Service.equipWeaponForGameTest(helper.getLevel(), boss, "SWORD");
        helper.assertTrue(OathstrikeEnchantment.getLevel(boss.getMainHandItem()) == 5
                        && level(helper, boss.getMainHandItem(), key("sharpness")) == 5
                        && level(helper, boss.getMainHandItem(), key("sweeping_edge")) == 3
                        && level(helper, boss.getMainHandItem(), key("fire_aspect")) == 2,
                "Sword loadout must have Oathstrike V, Sharpness V, Sweeping Edge III, Fire Aspect II.");
        OathkeeperStage3Service.equipWeaponForGameTest(helper.getLevel(), boss, "AXE");
        helper.assertTrue(level(helper, boss.getMainHandItem(), key("sharpness")) == 5
                        && level(helper, boss.getMainHandItem(), key("efficiency")) == 5,
                "Axe loadout must have Sharpness V and Efficiency V.");
        OathkeeperStage3Service.equipWeaponForGameTest(helper.getLevel(), boss, "CROSSBOW");
        var charged = boss.getMainHandItem().get(DataComponents.CHARGED_PROJECTILES);
        helper.assertTrue(OathvolleyEnchantment.getLevel(boss.getMainHandItem()) == OathvolleyEnchantment.MAX_LEVEL
                        && level(helper, boss.getMainHandItem(), key("multishot")) == 5
                        && level(helper, boss.getMainHandItem(), key("quick_charge")) == 3
                        && level(helper, boss.getMainHandItem(), key("piercing")) == 4
                        && level(helper, boss.getMainHandItem(), key("flame")) == 1
                        && charged != null && !charged.isEmpty(),
                "Crossbow loadout must have Oathvolley III, Multishot V, Quick Charge III, Piercing IV, Flame I, and a visible loaded arrow.");
        OathkeeperStage3Service.equipWeaponForGameTest(helper.getLevel(), boss, "SHIELD");
        helper.assertTrue(boss.getMainHandItem().is(Items.NETHERITE_SWORD)
                        && OathstrikeEnchantment.getLevel(boss.getMainHandItem()) == OathstrikeEnchantment.MAX_LEVEL
                        && level(helper, boss.getOffhandItem(), key("unbreaking")) == 5,
                "Defensive stance must keep Oathstrike V Sword in MAIN_HAND and Unbreaking V Shield in OFFHAND.");
        OathkeeperStage3Service.equipWeaponForGameTest(helper.getLevel(), boss, "HOE");
        helper.assertTrue(level(helper, boss.getMainHandItem(), key("sharpness")) == 5,
                "Hoe loadout must have Sharpness V.");

        boss.setPos(0.5D, 65.0D, 10.5D);
        for (int x = 0; x <= 10; x++) {
            for (int y = 0; y < 3; y++) {
                for (int z = -1; z <= 1; z++) {
                    helper.getLevel().setBlock(BlockPos.containing(boss.getX() + x,
                            boss.getY() + y, boss.getZ() + z), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        distantTarget.setPos(boss.getX() + 9.0D, boss.getY(), boss.getZ());
        boss.setTarget(distantTarget);
        boss.getSensing().tick();
        helper.assertTrue(boss.getSensing().hasLineOfSight(distantTarget),
                "The contextual weapon fixture must start with a genuinely visible target.");
        OathkeeperStage3Service.tickBossForGameTest(helper.getLevel(), boss, distantTarget);
        helper.assertTrue(boss.getMainHandItem().is(Items.CROSSBOW),
                "The live boss controller must switch to Crossbow for a distant visible target.");
        var liveCharged = boss.getMainHandItem().get(DataComponents.CHARGED_PROJECTILES);
        helper.assertTrue(liveCharged != null && !liveCharged.isEmpty(),
                "The live distant-range Crossbow must visibly carry a loaded arrow.");
        OathkeeperStage3Service.cleanupBossForGameTest(boss);
        helper.succeed();
    }


    @GameTest
    public void fallenOathkeeperBasicCrossbowAttackUsesSmartBallisticsAndScatterBoltOwnsSkyfall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer target = helper.makeMockServerPlayerInLevel();
        target.setPos(8.5D, 65.0D, 0.5D);
        target.setDeltaMovement(new Vec3(0.15D, 0.0D, 0.0D));
        target.getAbilities().invulnerable = true;
        Skeleton boss = OathkeeperStage3Service.spawnBossForGameTest(level, target);
        helper.assertTrue(boss != null && boss.isAlive(), "The Fallen Oathkeeper must spawn for ranged regression coverage.");
        if (boss == null) return;

        boss.setPos(0.5D, 65.0D, 0.5D);
        OathkeeperStage3Service.equipWeaponForGameTest(level, boss, "CROSSBOW");
        boss.setTarget(target);
        boss.getSensing().tick();
        helper.assertTrue(boss.getSensing().hasLineOfSight(target),
                "The basic Crossbow fixture must have a clear, cached Line of Sight.");
        OathvolleyService.fireBossBasicRangedAttack(boss, target, level, boss.getMainHandItem());

        var basicArrows = level.getEntitiesOfClass(AbstractArrow.class, boss.getBoundingBox().inflate(3.0D),
                arrow -> arrow.isAlive());
        helper.assertTrue(basicArrows.size() == 11,
                "The Multishot V basic ranged attack must produce eleven arrows in a readable horizontal fan.");
        Vec3 expectedDirection = target.getBoundingBox().getCenter().subtract(boss.getEyePosition()).normalize();
        for (AbstractArrow arrow : basicArrows) {
            helper.assertTrue(arrow.position().distanceTo(boss.getEyePosition()) < 1.0D,
                    "Basic ranged arrows must originate at the Crossbow boss, never above the target.");
            helper.assertTrue(arrow.getDeltaMovement().normalize().dot(expectedDirection) > 0.82D,
                    "Basic ranged arrows must use Smart Ballistic aim toward the player's hitbox center.");
            helper.assertTrue(OathvolleyService.arrowPierceLevelForGameTest(arrow) == 4 && arrow.isOnFire(),
                    "Basic ranged arrows must inherit Piercing IV and Flame I from the boss Crossbow.");
            arrow.discard();
        }

        helper.assertTrue(OathkeeperStage3Service.getScatterBoltTelegraphTicksForGameTest() == 30
                        && OathvolleyService.getBossSkyfallArrowCount() == 24
                        && Math.abs(OathvolleyService.getSkyfallScatterRadius() - 10.0D) < 0.001D
                        && Math.abs(OathvolleyService.getBossSkyfallHeight() - 22.0D) < 0.001D
                        && Math.abs(OathvolleyService.getBossSkyfallDamageMultiplier() - 1.6F) < 0.001F,
                "Scatter Bolt telegraphs for 30 ticks, then drops 24 evenly spaced arrows from +22 blocks in a ten-block radius at 1.6x damage.");
        OathkeeperStage3Service.executeSkillForGameTest(level, boss, target, "SCATTER_BOLT");
        var skyfallArrows = level.getEntitiesOfClass(AbstractArrow.class, target.getBoundingBox().inflate(12.0D, 24.0D, 12.0D),
                arrow -> arrow.isAlive());
        helper.assertTrue(skyfallArrows.size() == OathvolleyService.getBossSkyfallArrowCount(),
                "Only the Scatter Bolt skill execution must create the overhead Skyfall arrow pattern.");
        java.util.Set<String> scatterPoints = new java.util.HashSet<>();
        for (AbstractArrow arrow : skyfallArrows) {
            double dx = arrow.getX() - target.getX(), dz = arrow.getZ() - target.getZ();
            helper.assertTrue(arrow.getY() >= target.getY() + 21.99D,
                    "Scatter Bolt arrows must originate exactly 22 blocks above the locked target position.");
            helper.assertTrue(Math.abs(Math.sqrt(dx * dx + dz * dz) - 10.0D) < 0.05D,
                    "Each Scatter Bolt arrow must occupy the ten-block outer spread radius.");
            scatterPoints.add(Math.round(dx * 1000.0D) + ":" + Math.round(dz * 1000.0D));
        }
        helper.assertTrue(scatterPoints.size() == 24,
                "Scatter Bolt must use 24 distinct angular landing positions.");
        OathkeeperStage3Service.cleanupBossForGameTest(boss);
        helper.succeed();
    }



    @GameTest
    public void fallenOathkeeperVictoryLootQueuesWhenInventoryIsFull(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++)
            player.getInventory().setItem(slot, new ItemStack(Items.NETHERITE_SWORD));
        UUID bossId = UUID.randomUUID();
        OathkeeperStage3Service.awardVictoryRewardsForGameTest(player, bossId);
        var pending = OathboundSavedData.get(player.level().getServer()).takePendingSoulbound(player.getUUID());
        int diamonds = 0, goldBlocks = 0, totems = 0;
        for (ItemStack stack : pending) {
            if (stack.is(Items.DIAMOND)) diamonds += stack.getCount();
            if (stack.is(Items.GOLD_BLOCK)) goldBlocks += stack.getCount();
            if (stack.is(Items.TOTEM_OF_UNDYING)) totems += stack.getCount();
        }
        helper.assertTrue(diamonds == 30 && goldBlocks == 30 && totems == 10,
                "All 70 final-boss item rewards must enter the Soulbound queue when inventory is full.");
        helper.assertTrue(player.experienceLevel == 100
                        && KarshaSavedData.get(player.level().getServer()).getBalance(player.getUUID()) == 500L,
                "A full inventory must not prevent the +100 XP level or +500 Karsha victory rewards.");
        helper.succeed();
    }

    @GameTest
    public void fallenOathkeeperRainArrowUsesDenseTenBlockCircleFromTwentyTwoBlocks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer target = helper.makeMockServerPlayerInLevel();
        target.setPos(18.5D, 65.0D, 0.5D);
        target.getAbilities().invulnerable = true;
        Skeleton boss = OathkeeperStage3Service.spawnBossForGameTest(level, target);
        helper.assertTrue(boss != null && boss.isAlive(), "The Fallen Oathkeeper must spawn for Rain Arrow coverage.");
        if (boss == null) return;
        boss.setPos(0.5D, 65.0D, 0.5D);
        OathkeeperStage3Service.equipWeaponForGameTest(level, boss, "CROSSBOW");
        for (int x = 1; x < 18; x++) {
            for (int y = 65; y <= 68; y++) {
                for (int z = -1; z <= 1; z++) {
                    level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        boss.getSensing().tick();
        helper.assertTrue(boss.getSensing().hasLineOfSight(target),
                "Rain Arrow fixture must have a clear line of sight after removing test-world obstructions.");
        Vec3 locked = target.position();
        helper.assertTrue(OathvolleyService.getBossSkyfallTelegraphTicks() == 30
                        && OathvolleyService.getBossRainArrowCount() == 317
                        && Math.abs(OathvolleyService.getBossRainArrowRadius() - 5.0D) < 0.001D
                        && Math.abs(OathvolleyService.getBossRainArrowSpacing() - 0.5D) < 0.001D
                        && Math.abs(OathvolleyService.getBossSkyfallHeight() - 22.0D) < 0.001D,
                "Rain Arrow telegraphs for 30 ticks and creates a 0.5-block grid inside a five-block radius from +22.");
        OathkeeperStage3Service.executeSkillForGameTest(level, boss, target, "RAIN_ARROW");
        var rainArrows = level.getEntitiesOfClass(AbstractArrow.class,
                target.getBoundingBox().inflate(6.0D, 24.0D, 6.0D), AbstractArrow::isAlive);
        helper.assertTrue(rainArrows.size() == OathvolleyService.getBossRainArrowCount(),
                "Rain Arrow must create every grid point inside the ten-by-ten circle; expected "
                        + OathvolleyService.getBossRainArrowCount() + ", found " + rainArrows.size() + ".");
        java.util.Set<Double> xCoordinates = new java.util.HashSet<>();
        java.util.Set<Double> zCoordinates = new java.util.HashSet<>();
        for (AbstractArrow arrow : rainArrows) {
            double dx = arrow.getX() - locked.x, dz = arrow.getZ() - locked.z;
            xCoordinates.add(Math.round(dx * 2.0D) / 2.0D);
            zCoordinates.add(Math.round(dz * 2.0D) / 2.0D);
            helper.assertTrue(dx * dx + dz * dz <= 25.001D,
                    "Every Rain Arrow landing point must remain inside the radius-five circle.");
            helper.assertTrue(arrow.getY() >= locked.y + 21.99D,
                    "Every Rain Arrow projectile must originate 22 blocks above the locked target point.");
        }
        helper.assertTrue(xCoordinates.size() == 21 && zCoordinates.size() == 21,
                "Rain Arrow must preserve half-block grid spacing across both horizontal axes.");
        OathkeeperStage3Service.cleanupBossForGameTest(boss);
        helper.succeed();
    }

    @GameTest
    public void fallenOathkeeperCrossbowSkillsRespectDistanceAndLineOfSight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer blockedTarget = helper.makeMockServerPlayerInLevel();
        Skeleton blockedBoss = OathkeeperStage3Service.spawnBossForGameTest(level, blockedTarget);
        blockedBoss.setPos(0.5D, 65.0D, 0.5D);
        blockedTarget.setPos(20.5D, 65.0D, 0.5D);
        for (int y = 65; y <= 68; y++) {
            for (int z = -1; z <= 1; z++) {
                level.setBlock(new BlockPos(10, y, z), Blocks.STONE.defaultBlockState(), 3);
            }
        }
        helper.assertTrue(!OathkeeperStage3Service.canExecuteSkillAtCurrentRangeForGameTest(
                        blockedBoss, blockedTarget, "SUPPRESSING_SHOT")
                        && !OathkeeperStage3Service.canExecuteSkillAtCurrentRangeForGameTest(
                        blockedBoss, blockedTarget, "PIERCING_VOLLEY"),
                "Pinning Bolt and Rapid Fire must be suppressed when a wall blocks line of sight.");
        helper.assertTrue(!OathkeeperStage3Service.canExecuteSkillAtCurrentRangeForGameTest(
                        blockedBoss, blockedTarget, "SCATTER_BOLT")
                        && !OathkeeperStage3Service.canExecuteSkillAtCurrentRangeForGameTest(
                        blockedBoss, blockedTarget, "RAIN_ARROW"),
                "Both overhead Crossbow skills must be suppressed whenever a wall blocks line of sight.");
        int arrowsBeforeBlockedScatter = level.getEntitiesOfClass(AbstractArrow.class,
                blockedTarget.getBoundingBox().inflate(12.0D, 24.0D, 12.0D), AbstractArrow::isAlive).size();
        OathvolleyService.fireBossSkyfall(blockedBoss, blockedTarget, level, blockedTarget.position());
        OathvolleyService.fireBossRainArrow(blockedBoss, blockedTarget, level, blockedTarget.position());
        int arrowsAfterBlockedScatter = level.getEntitiesOfClass(AbstractArrow.class,
                blockedTarget.getBoundingBox().inflate(12.0D, 24.0D, 12.0D), AbstractArrow::isAlive).size();
        helper.assertTrue(arrowsAfterBlockedScatter == arrowsBeforeBlockedScatter,
                "The release-time LOS guard must prevent Scatter Bolt and Rain Arrow from spawning through cover.");
        OathkeeperStage3Service.cleanupBossForGameTest(blockedBoss);

        ServerPlayer clearTarget = helper.makeMockServerPlayerInLevel();
        Skeleton clearBoss = OathkeeperStage3Service.spawnBossForGameTest(level, clearTarget);
        clearBoss.setPos(0.5D, 65.0D, 10.5D);
        clearTarget.setPos(7.5D, 65.0D, 10.5D);
        helper.assertTrue(OathkeeperStage3Service.basicRangedAttackAllowedForGameTest(clearBoss, clearTarget)
                        && OathkeeperStage3Service.canExecuteSkillAtCurrentRangeForGameTest(
                        clearBoss, clearTarget, "SUPPRESSING_SHOT")
                        && !OathkeeperStage3Service.canExecuteSkillAtCurrentRangeForGameTest(
                        clearBoss, clearTarget, "PIERCING_VOLLEY"),
                "Basic ranged and Pinning Bolt use 6–36 blocks; Rapid Fire requires at least 8 blocks.");
        clearTarget.setPos(32.5D, 65.0D, 10.5D);
        helper.assertTrue(OathkeeperStage3Service.canExecuteSkillAtCurrentRangeForGameTest(
                        clearBoss, clearTarget, "PIERCING_VOLLEY"),
                "Rapid Fire must remain valid at its 32-block upper boundary.");
        clearTarget.setPos(40.5D, 65.0D, 10.5D);
        helper.assertTrue(OathkeeperStage3Service.canExecuteSkillAtCurrentRangeForGameTest(
                        clearBoss, clearTarget, "SCATTER_BOLT")
                        && !OathkeeperStage3Service.basicRangedAttackAllowedForGameTest(clearBoss, clearTarget),
                "Skyfall reaches 40 blocks while the basic Crossbow shot stops at 36 blocks.");
        clearTarget.setPos(41.5D, 65.0D, 10.5D);
        helper.assertTrue(!OathkeeperStage3Service.canExecuteSkillAtCurrentRangeForGameTest(
                        clearBoss, clearTarget, "SCATTER_BOLT"),
                "The boss must close distance instead of firing Skyfall beyond 40 blocks.");
        OathkeeperStage3Service.cleanupBossForGameTest(clearBoss);
        helper.succeed();
    }

    @GameTest
    public void oathkeeperHoeSummonsSpawnAroundBossAndCannotDamageTheirOwner(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OathkeeperStage3Service.resetSummonsForGameTest(level);
        ServerPlayer challenger = helper.makeMockServerPlayerInLevel();
        Skeleton boss = OathkeeperStage3Service.spawnBossForGameTest(level, challenger);
        BlockPos summonCenter = helper.absolutePos(new BlockPos(2, 1, 2));
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                if (x * x + z * z <= 25) {
                    level.setBlock(summonCenter.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 3);
                }
            }
        }
        boss.setPos(summonCenter.getX() + 0.5D, summonCenter.getY(), summonCenter.getZ() + 0.5D);
        challenger.setPos(summonCenter.getX() + 20.5D, summonCenter.getY(), summonCenter.getZ() + 0.5D);
        OathkeeperStage3Service.summonUndeadForGameTest(level, boss, challenger, 2, 2);
        helper.assertTrue(OathkeeperStage3Service.summonCountForBossForGameTest(boss.getUUID()) == 4,
                "Hoe summon must create its requested undead retinue.");
        helper.assertTrue(OathkeeperStage3Service.summonsSpawnAroundBossForGameTest(level, boss, challenger),
                "Every summoned undead must spawn 2–4 blocks around the boss on safe ground, not around the player.");
        helper.assertTrue(OathkeeperStage3Service.allSummonsProtectedFromBossForGameTest(level, boss),
                "Boss melee/AoE damage and summon retaliation must be blocked for the same encounter.");
        OathkeeperStage3Service.cleanupBossForGameTest(boss);
        helper.succeed();
    }

    @GameTest
    public void oathreapSummonsBoundedUndeadAndCleansThemAtDuelEnd(GameTestHelper helper) {
        ServerPlayer challenger = helper.makeMockServerPlayerInLevel();
        challenger.setGameMode(GameType.SURVIVAL);
        challenger.getAbilities().invulnerable = false;
        ServerLevel level = helper.getLevel();
        OathkeeperStage3Service.resetSummonsForGameTest(level);
        Skeleton boss = OathkeeperStage3Service.spawnBossForGameTest(level, challenger);
        BlockPos summonCenter = helper.absolutePos(new BlockPos(2, 1, 2));
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                if (x * x + z * z <= 25) {
                    level.setBlock(summonCenter.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 3);
                }
            }
        }
        boss.setPos(summonCenter.getX() + 0.5D, summonCenter.getY(), summonCenter.getZ() + 0.5D);
        challenger.setHealth(challenger.getMaxHealth());
        challenger.setPos(boss.getX() + 1.0D, boss.getY(), boss.getZ() + 1.0D);
        OathkeeperStage3Service.summonUndeadForGameTest(level, boss, challenger, 2, 0);
        helper.assertTrue(OathkeeperStage3Service.summonCountForBossForGameTest(boss.getUUID()) == 2,
                "Zombie Summon must create exactly two adult Zombies.");
        OathkeeperStage3Service.summonUndeadForGameTest(helper.getLevel(), boss, challenger, 0, 2);
        helper.assertTrue(OathkeeperStage3Service.summonCountForBossForGameTest(boss.getUUID()) == 4,
                "Skeleton Summon must add exactly two Skeletons.");
        OathkeeperStage3Service.summonUndeadForGameTest(helper.getLevel(), boss, challenger, 2, 2);
        helper.assertTrue(OathkeeperStage3Service.summonCountForBossForGameTest(boss.getUUID()) == 8,
                "Undead Army must add two Zombies and two Skeletons.");
        helper.assertTrue(OathkeeperStage3Service.summonsAssignedToChallengerForGameTest(boss.getUUID(), challenger.getUUID()),
                "The Oathreap retinue must be bound to the challenger UUID.");
        String summonValidation = OathkeeperStage3Service.summonLoadoutValidationForGameTest(helper.getLevel(), boss.getUUID(), challenger);
        helper.assertTrue("ok".equals(summonValidation),
                "Oathreap summon loadout validation failed: " + summonValidation);
        helper.assertTrue(OathkeeperStage3Service.activeSummonCountForGameTest() <= 20
                        && OathkeeperStage3Service.summonCapForGameTest() == 20,
                "The shared active undead cap must never exceed twenty.");
        OathkeeperStage3Service.cleanupBossForGameTest(boss);
        helper.assertTrue(OathkeeperStage3Service.activeSummonCountForGameTest() == 0,
                "Ending the boss encounter must clear all summons owned by the boss.");
        helper.succeed();
    }


    @GameTest
    public void oathvolleySkillArrowsAreCreativeOnlyAndExpireAfterFortyGroundTicks(GameTestHelper helper) {
        ServerPlayer challenger = helper.makeMockServerPlayerInLevel();
        challenger.getAbilities().invulnerable = true;
        Skeleton boss = OathkeeperStage3Service.spawnBossForGameTest(helper.getLevel(), challenger);
        var arrow = OathkeeperStage3Service.spawnTestProjectileForGameTest(helper.getLevel(), boss, challenger);
        helper.assertTrue(arrow.pickup == net.minecraft.world.entity.projectile.arrow.AbstractArrow.Pickup.CREATIVE_ONLY,
                "Boss skill arrows must never be recoverable through ordinary survival pickup.");
        ItemStack crossbow = new ItemStack(Items.CROSSBOW);
        Holder<Enchantment> multishot = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key("multishot"));
        Holder<Enchantment> piercing = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key("piercing"));
        Holder<Enchantment> flame = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key("flame"));
        Holder<Enchantment> oathvolley = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathvolleyEnchantment.KEY);
        ItemEnchantments.Mutable crossbowEnchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        crossbowEnchantments.set(multishot, 10);
        crossbowEnchantments.set(piercing, 4);
        crossbowEnchantments.set(flame, 1);
        crossbowEnchantments.set(oathvolley, OathvolleyEnchantment.MAX_LEVEL);
        crossbow.set(DataComponents.ENCHANTMENTS, crossbowEnchantments.toImmutable());
        OathvolleyService.applyCrossbowEnchantmentsForGameTest(arrow, crossbow, helper.getLevel());
        helper.assertTrue(OathvolleyService.getRapidFireShotCount(10) == 21
                        && OathvolleyService.arrowPierceLevelForGameTest(arrow) == 4
                        && arrow.isOnFire()
                        && OathvolleyEnchantment.getLevel(crossbow) == OathvolleyEnchantment.MAX_LEVEL,
                "Multishot X must fan out to twenty-one arrows; Piercing IV, Flame I and Oathvolley III must apply to skill shots.");
        OathvolleyService.setArrowInGroundForGameTest(arrow, true);
        for (int i = 0; i < 39; i++) OathvolleyService.tickTrackedArrowsForGameTest();
        helper.assertTrue(arrow.isAlive(), "A skill arrow must remain for the first 39 in-ground ticks.");
        OathvolleyService.tickTrackedArrowsForGameTest();
        helper.assertTrue(!arrow.isAlive(), "A skill arrow must be discarded on its 40th in-ground tick.");
        OathkeeperStage3Service.cleanupBossForGameTest(boss);
        helper.succeed();
    }


    @GameTest
    public void oathvolleyUsesHundredTickRapidFireAndGravityCompensatedLead(GameTestHelper helper) {
        ServerPlayer target = helper.makeMockServerPlayerInLevel();
        target.setDeltaMovement(new Vec3(0.1D, 0.0D, 0.0D));
        Vec3 center = target.getBoundingBox().getCenter();
        Vec3 predicted = OathvolleyService.getPredictedTargetPoint(target, 20.0D);
        helper.assertTrue(OathvolleyService.getRapidFireDurationTicks() == 100
                        && OathvolleyService.getRapidFireInterval(0) == 2
                        && OathvolleyService.getRapidFireInterval(3) == 2
                        && OathvolleyService.getFallenOathkeeperRapidFireIntervalTicks() == 3
                        && OathvolleyService.getFallenOathkeeperRapidFireShotCount() == 34
                        && OathvolleyService.getBossRapidFireIntervalTicks() == 5
                        && OathvolleyService.getBossRapidFireShotCount() == 3,
                "Player Rapid Fire keeps its two-tick interval; Fallen Oathkeeper Piercing Volley lasts 100 ticks with three-arrow waves every three ticks.");
        helper.assertTrue(OathvolleyService.getRemnantRapidFireIntervalTicks() == 4
                        && Math.abs(OathvolleyService.getRemnantSkyfallDamageMultiplier() - 1.25F) < 0.001F,
                "Stage 2 Oathbound Remnant uses a four-tick (0.2-second) Rapid Fire interval and retains 1.25x Skyfall damage.");
        helper.assertTrue(Math.abs(predicted.x - (center.x + 2.0D)) < 0.0001D
                        && Math.abs(predicted.y - (center.y + 10.0D)) < 0.0001D,
                "Smart Ballistic must lead by target velocity over flight time and compensate gravity at 0.05.");
        helper.succeed();
    }


    @GameTest
    public void fallenOathkeeperPiercingVolleyUsesThreeArrowsEveryThreeTicks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer target = helper.makeMockServerPlayerInLevel();
        Skeleton boss = OathkeeperStage3Service.spawnBossForGameTest(level, target);
        boss.setPos(0.5D, 100.0D, 0.5D);
        target.setPos(12.5D, 100.0D, 0.5D);
        OathkeeperStage3Service.equipWeaponForGameTest(level, boss, "CROSSBOW");
        boss.getSensing().tick();
        helper.assertTrue(boss.getSensing().hasLineOfSight(target),
                "The test setup must establish a clear cached Line of Sight before starting Piercing Volley.");
        OathvolleyService.startBossLightRapidFire(boss, target, level, boss.getMainHandItem());
        long now = level.getGameTime();
        OathvolleyService.tickBossRapidFire(boss, level, now);
        int firstWave = level.getEntitiesOfClass(AbstractArrow.class, boss.getBoundingBox().inflate(24.0D), AbstractArrow::isAlive).size();
        OathvolleyService.tickBossRapidFire(boss, level, now + 2L);
        int beforeNextWave = level.getEntitiesOfClass(AbstractArrow.class, boss.getBoundingBox().inflate(24.0D), AbstractArrow::isAlive).size();
        OathvolleyService.tickBossRapidFire(boss, level, now + 3L);
        int secondWave = level.getEntitiesOfClass(AbstractArrow.class, boss.getBoundingBox().inflate(24.0D), AbstractArrow::isAlive).size();
        helper.assertTrue(firstWave == 3 && beforeNextWave == 3 && secondWave == 6,
                "Piercing Volley must emit three arrows at tick 0, none before tick 3, then three more.");
        OathkeeperStage3Service.cleanupBossForGameTest(boss);
        helper.succeed();
    }

    @GameTest
    public void fallenOathkeeperAxeSkillsUseApprovedDamageValues(GameTestHelper helper) {
        helper.assertTrue(OathkeeperStage3Service.getAxeSkillDamageForGameTest("SHATTER_GUARD") == 9.0F,
                "Shatter Guard must use nine direct damage.");
        helper.assertTrue(OathkeeperStage3Service.getAxeSkillDamageForGameTest("IRON_CLEAVE") == 10.0F
                        && OathkeeperStage3Service.getAxeSkillCleaveDamageForGameTest("IRON_CLEAVE") == 3.0F,
                "Iron Cleave must use ten direct damage plus three cleave damage.");
        helper.assertTrue(OathkeeperStage3Service.getAxeSkillDamageForGameTest("EARTH_SLAM") == 8.0F,
                "Earth Slam must use eight damage.");
        helper.succeed();
    }


    @GameTest
    public void leylineSupportsAllVanillaDurabilityEquipmentFamilies(GameTestHelper helper) {
        LeylineItemFlexData.get(helper.getLevel().getServer()).refreshRuntime(helper.getLevel().getServer());
        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        ItemStack armor = new ItemStack(Items.DIAMOND_CHESTPLATE);
        ItemStack shield = new ItemStack(Items.SHIELD);
        helper.assertTrue(LeylineEnchantment.SUPPORTED_ITEMS.location().toString().equals("minecraft:enchantable/durability"),
                "Leyline must bind directly to the vanilla durability enchantable tag.");
        helper.assertTrue(LeylineEnchantment.isSupportedStack(pickaxe)
                        && LeylineEnchantment.isSupportedStack(armor)
                        && LeylineEnchantment.isSupportedStack(shield),
                "Pickaxes, armor, and shields with durability must all be eligible for Leyline.");
        helper.succeed();
    }

    @GameTest
    public void voidArenaDeathInventorySnapshotRestoresAllSlotsAndTrialOathstrikeLevels(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        UUID weaponId = UUID.randomUUID();
        player.getInventory().setItem(0, createTrialSword(helper, weaponId, 2));
        player.getInventory().setItem(5, createTrialSword(helper, weaponId, 3));
        player.getInventory().setItem(40, createTrialSword(helper, weaponId, 1));
        player.getInventory().setItem(10, new ItemStack(Items.GOLDEN_APPLE, 7));
        player.getInventory().setItem(36, new ItemStack(Items.DIAMOND_HELMET));
        player.getInventory().setItem(37, new ItemStack(Items.DIAMOND_CHESTPLATE));
        helper.assertTrue(OathkeeperStage3Service.stashInventoryForGameTest(player),
                "The full main/armor/offhand inventory snapshot must be persisted before vanilla death drops.");
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            helper.assertTrue(player.getInventory().getItem(slot).isEmpty(),
                    "Every inventory slot must be cleared before vanilla death-drop processing.");
        }
        OathkeeperStage3Service.restoreInventoryForGameTest(player);
        helper.assertTrue(player.getInventory().getItem(0).is(Items.DIAMOND_SWORD)
                        && player.getInventory().getItem(5).is(Items.DIAMOND_SWORD)
                        && player.getInventory().getItem(40).is(Items.DIAMOND_SWORD)
                        && player.getInventory().getItem(10).getCount() == 7
                        && player.getInventory().getItem(36).is(Items.DIAMOND_HELMET)
                        && player.getInventory().getItem(37).is(Items.DIAMOND_CHESTPLATE),
                "Main inventory, armor, and offhand contents must return to their original slots intact.");
        for (int slot : new int[]{0, 5, 40}) {
            ItemStack sword = player.getInventory().getItem(slot);
            helper.assertTrue(!OathkeeperStage3Service.isTrialStackForGameTest(sword)
                            && OathstrikeEnchantment.getLevel(sword) == (slot == 0 ? 2 : slot == 5 ? 3 : 1),
                    "The death snapshot itself must already contain the original Oathstrike level, with no Trial Oathstrike V marker.");
        }
        helper.succeed();
    }

    @GameTest
    public void fallenOathkeeperTransitionsToSamsaraAndUsesSoulHarvestEconomy(GameTestHelper helper) {
        // Keep the global summon cap deterministic across isolated GameTest fixtures.
        OathkeeperStage3Service.resetSummonsForGameTest(helper.getLevel());
        ServerPlayer target = helper.makeMockServerPlayerInLevel();
        Skeleton boss = OathkeeperStage3Service.spawnBossForGameTest(helper.getLevel(), target);
        helper.assertTrue(boss != null && boss.isAlive(), "Boss must spawn for Samsara regression coverage.");
        if (boss == null) return;
        helper.assertTrue(Math.abs(boss.getMaxHealth() - 300.0F) < 0.001F
                        && Math.abs(boss.getHealth() - 300.0F) < 0.001F,
                "Phase 1 must start with a complete 300 HP pool.");
        helper.assertTrue(!OathkeeperStage3Service.phaseTwoForGameTest(1.0F)
                        && OathkeeperStage3Service.phaseTwoForGameTest(0.0F),
                "Phase 2 begins only after Phase 1's full 300 HP pool is depleted.");
        OathkeeperStage3Service.triggerPhaseTwoForGameTest(boss);
        helper.assertTrue(Math.abs(boss.getMaxHealth() - 300.0F) < 0.001F && Math.abs(boss.getHealth() - 300.0F) < 0.001F,
                "Phase 2 must receive its own 300 HP pool.");
        OathkeeperStage3Service.triggerSamsaraForGameTest(boss);
        // The retinue economy assertion needs a deterministic 2-block-high spawn platform.
        BlockPos summonFloor = BlockPos.containing(boss.getX(), boss.getY() - 1.0D, boss.getZ());
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
            helper.getLevel().setBlock(summonFloor.offset(dx, 0, dz), Blocks.STONE.defaultBlockState(), 3);
            helper.getLevel().setBlock(summonFloor.offset(dx, 1, dz), Blocks.AIR.defaultBlockState(), 3);
            helper.getLevel().setBlock(summonFloor.offset(dx, 2, dz), Blocks.AIR.defaultBlockState(), 3);
        }
        helper.assertTrue(OathkeeperStage3Service.countEGappleForGameTest(target) == 60,
                "Phase 3 Samsara Awakening must grant the third and final 20 E'Gapple supply.");
        helper.assertTrue(OathkeeperStage3Service.isPhaseThreeForGameTest(boss)
                        && Math.abs(boss.getMaxHealth() - 1000.0F) < 0.001F
                        && Math.abs(boss.getHealth() - 1000.0F) < 0.001F,
                "Lethal Phase 2 damage must awaken Phase 3 Samsara at 1,000 HP instead of killing the boss.");
        helper.assertTrue(!OathkeeperStage3Service.interceptBossDeathForSamsara(boss)
                        && OathkeeperStage3Service.countEGappleForGameTest(target) == 60,
                "Samsara must activate only once per encounter.");
        OathkeeperStage3Service.summonUndeadForGameTest(helper.getLevel(), boss, target, 2, 0);
        helper.assertTrue(Math.abs(boss.getHealth() - 999.0F) < 0.001F,
                "Two successful summons must consume exactly 1 HP in Phase 3.");
        OathkeeperStage3Service.summonUndeadForGameTest(helper.getLevel(), boss, target, 2, 2);
        helper.assertTrue(Math.abs(boss.getHealth() - 997.0F) < 0.001F,
                "Four successful summons must consume exactly 2 HP in Phase 3.");
        for (int i = 0; i < 6; i++) OathkeeperStage3Service.recordSummonDeathForGameTest(boss);
        helper.assertTrue(Math.abs(boss.getHealth() - 998.0F) < 0.001F,
                "Every six dead boss-owned summons must restore exactly 1 HP.");
        OathkeeperStage3Service.cleanupBossForGameTest(boss);
        helper.succeed();
    }

    @GameTest
    public void fallenOathkeeperDualWieldCombosUseApprovedLoadoutsAndArenaCoordinates(GameTestHelper helper) {
        ServerPlayer target = helper.makeMockServerPlayerInLevel();
        Skeleton boss = OathkeeperStage3Service.spawnBossForGameTest(helper.getLevel(), target);
        helper.assertTrue(boss != null && boss.isAlive(), "Boss must spawn for dual-wield combo coverage.");
        if (boss == null) return;
        helper.assertTrue(Math.abs(boss.getX() - 0.5D) < 0.001D
                        && Math.abs(boss.getY() - 66.0D) < 0.001D
                        && Math.abs(boss.getZ() - 0.5D) < 0.001D,
                "The boss must spawn at the center altar position (0.5, 66, 0.5).");
        helper.assertTrue(Math.abs(OathkeeperStage3Service.bossFollowRangeForGameTest(boss) - 128.0D) < 0.001D,
                "The boss FOLLOW_RANGE must cover the complete 98 x 98 arena.");
        Vec3 playerSpawn = OathkeeperStage3Service.duelPlayerSpawnForGameTest();
        helper.assertTrue(playerSpawn.equals(new Vec3(-43.5D, 65.0D, -43.5D)),
                "The challenger spawn must be (-43.5, 65, -43.5), facing diagonally toward the altar.");
        helper.assertTrue(OathkeeperStage3Service.getTwinOathDashStacksForGameTest() == 6
                        && OathkeeperStage3Service.getTwinOathDashDistanceForGameTest()
                        == 2.0D * OathkeeperStage3Service.getStandardLungeDistanceForGameTest(),
                "Twin Oath must double the standard Lunge distance and triple-stack baseline (six dash charges).");
        String[] combos = {"TWIN_OATH_DUAL_BLADE_DASH", "OATHBREAKERS_CHARGE", "VOLLEY_RUSH", "NECROTIC_BASTION", "GRAVE_CLEAVE", "TWIN_VOLLEY"};
        for (String combo : combos) {
            OathkeeperStage3Service.equipComboLoadoutForGameTest(helper.getLevel(), boss, combo);
            helper.assertTrue(OathkeeperStage3Service.isComboLoadoutForGameTest(boss, combo),
                    "Incorrect dual-wield hand pairing for " + combo);
        }
        target.setPos(boss.getX() + 1.0D, boss.getY(), boss.getZ());
        target.setPos(boss.getX() + 4.5D, boss.getY(), boss.getZ());
        boss.setDeltaMovement(Vec3.ZERO);
        OathkeeperStage3Service.executeComboForGameTest(helper.getLevel(), boss, target, "OATHBREAKERS_CHARGE");
        helper.assertTrue(boss.getOffhandItem().is(Items.NETHERITE_SWORD)
                        && OathstrikeEnchantment.getLevel(boss.getOffhandItem()) == 5
                        && boss.getDeltaMovement().horizontalDistanceSqr() > 0.0D,
                "Oathbreaker's Charge must execute Oathstrike V Lunge from the offhand sword while the axe stays in MAIN_HAND.");
        target.setPos(boss.getX() + 8.5D, boss.getY(), boss.getZ());
        boss.setTarget(target);
        boss.getSensing().tick();
        OathkeeperStage3Service.executeComboForGameTest(helper.getLevel(), boss, target, "VOLLEY_RUSH");
        var comboVolley = helper.getLevel().getEntitiesOfClass(AbstractArrow.class, boss.getBoundingBox().inflate(3.0D),
                arrow -> arrow.isAlive());
        helper.assertTrue(comboVolley.size() == 11,
                "Volley Rush must fire the Multishot V suppressing fan before its offhand Oathstrike Lunge.");
        for (AbstractArrow arrow : comboVolley) arrow.discard();
        target.setPos(boss.getX() + 8.5D, boss.getY(), boss.getZ()); boss.setTarget(target); boss.getSensing().tick();
        helper.assertTrue(OathkeeperStage3Service.basicRangedAttackAllowedForGameTest(boss, target),
                "Twin Volley requires a valid ranged line of sight before firing.");
        OathkeeperStage3Service.executeComboForGameTest(helper.getLevel(), boss, target, "TWIN_VOLLEY");
        for (int shot=0; shot<OathkeeperStage3Service.getTwinVolleyShotsForGameTest(); shot++)
            OathkeeperStage3Service.tickTwinVolleyForGameTest(helper.getLevel(),boss,target,helper.getLevel().getGameTime()+shot*OathkeeperStage3Service.getTwinVolleyIntervalForGameTest());
        var twinVolley=helper.getLevel().getEntitiesOfClass(AbstractArrow.class,boss.getBoundingBox().inflate(3.0D),arrow->arrow.isAlive());
        helper.assertTrue(twinVolley.size()==6,"Twin Volley must fire six alternating single-arrow shots.");
        for(AbstractArrow arrow:twinVolley) arrow.discard();

        OathkeeperStage3Service.equipBossWeaponForGameTest(helper.getLevel(), boss, "SWORD");
        target.setPos(boss.getX() + 1.0D, boss.getY(), boss.getZ());
        OathkeeperStage3Service.activateBossParryForGameTest(boss, 8);
        float bossHealthBeforeParry = boss.getHealth();
        boolean playerHitWasAllowed = OathkeeperStage3Service.bossParryAllowsDamageForGameTest(boss, target, 8.0F);
        helper.assertTrue(OathkeeperStage3Service.isBossParryActiveForGameTest(boss)
                        && !playerHitWasAllowed
                        && Math.abs(boss.getHealth() - bossHealthBeforeParry) < 0.001F
                        && OathstrikeService.hasCounterAttackForGameTest(boss)
                        && OathstrikeService.getBossParryCooldownTicks() == 160,
                "A boss Parry must negate damage, open the twenty-five-tick exact-damage counter window, and enforce a 160-tick internal cooldown.");
        OathkeeperStage3Service.cleanupBossForGameTest(boss);
        helper.succeed();
    }

    private static ItemStack createTrialSword(GameTestHelper helper, UUID weaponId, int originalLevel) {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        Holder<Enchantment> oathstrike = helper.getLevel().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchantments.set(oathstrike, OathstrikeEnchantment.MAX_LEVEL);
        sword.set(DataComponents.ENCHANTMENTS, enchantments.toImmutable());
        CustomData.update(DataComponents.CUSTOM_DATA, sword, tag -> {
            tag.putBoolean("TrialOathstrike", true);
            tag.putString("TrialOathstrikeWeapon", weaponId.toString());
            tag.putInt("TrialOathstrikeOriginal", originalLevel);
        });
        return sword;
    }

    private static ResourceKey<Enchantment> key(String path) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("minecraft", path));
    }

    private static int level(GameTestHelper helper, ItemStack stack, ResourceKey<Enchantment> key) {
        Holder<Enchantment> enchantment = helper.getLevel().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        return stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).getLevel(enchantment);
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
    private static int countInventoryItem(ServerPlayer player, net.minecraft.world.item.Item item) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(item)) count += stack.getCount();
        }
        return count;
    }


}
