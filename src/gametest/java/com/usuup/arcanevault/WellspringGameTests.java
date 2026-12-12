package com.usuup.arcanevault;

import java.lang.reflect.Method;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ExperienceBottleItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class WellspringGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void vesselCollectsXpOnlyWhileInPlayerInventory(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack vessel = new ItemStack(WellspringVesselItem.INSTANCE);
        player.getInventory().setItem(10, vessel);

        WellspringVesselService.recordExperience(player, 850);
        helper.assertTrue(WellspringVesselService.getStoredExperience(vessel) == 850,
                "A Wellspring Vessel in a regular inventory slot must store awarded XP");

        player.getInventory().setItem(10, ItemStack.EMPTY);
        WellspringVesselService.recordExperience(player, 100);
        helper.assertTrue(WellspringVesselService.getStoredExperience(vessel) == 850,
                "A Vessel outside the player's inventory must not collect XP");
        helper.succeed();
    }

    @GameTest
    public void normalPlayerExperienceAwardsAutomaticallyFillVessel(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack vessel = new ItemStack(WellspringVesselItem.INSTANCE);
        player.getInventory().setItem(10, vessel);

        int awarded = LeylineXpAccounting.processPlayerExperienceAward(player, 125);
        helper.assertTrue(awarded == 125,
                "The XP accounting hook must preserve the normal award before any Wellspring is unlocked");
        helper.assertTrue(WellspringVesselService.getStoredExperience(vessel) == 125,
                "A normal player XP award must automatically accumulate in the carried Vessel");

        player.getInventory().setItem(10, ItemStack.EMPTY);
        LeylineXpAccounting.processPlayerExperienceAward(player, 50);
        helper.assertTrue(WellspringVesselService.getStoredExperience(vessel) == 125,
                "XP awards must not accumulate after the Vessel leaves the player's inventory");
        helper.succeed();
    }

    @GameTest
    public void vesselIsNotAThrowableExperienceBottle(GameTestHelper helper) {
        Item vesselItem = WellspringVesselItem.INSTANCE;
        helper.assertTrue(!(vesselItem instanceof ExperienceBottleItem),
                "The Wellspring Vessel must remain a plain Item, never a throwable ExperienceBottleItem");
        helper.succeed();
    }

    @GameTest
    public void wellspringUnlocksConsumeOnlyTheRequiredXpAndKeepTheVessel(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack vessel = new ItemStack(WellspringVesselItem.INSTANCE);
        player.getInventory().setItem(0, vessel);

        for (int level = 1; level <= 3; level++) {
            WellspringVesselService.recordExperience(player, WellspringVesselService.requiredExperience(level));
            helper.assertTrue(WellspringVesselService.unlock(player, level),
                    "Wellspring level " + level + " must unlock when its XP threshold is met");
            helper.assertTrue(WellspringVesselService.getStoredLevel(vessel) == level,
                    "The Vessel must retain the unlocked level");
            helper.assertTrue(WellspringVesselService.getStoredExperience(vessel) == 0,
                    "The required XP must be consumed and the Vessel progress reset");
            helper.assertTrue(!vessel.isEmpty(),
                    "Unlocking a Wellspring level must not consume the Vessel item");
            if (level == 1) {
                helper.assertTrue(!WellspringVesselService.unlock(player, level),
                        "A duplicate unlock request must be rejected");
                helper.assertTrue(WellspringVesselService.getStoredLevel(vessel) == 1,
                        "A duplicate request must not alter the unlocked level");
            }
        }

        helper.assertTrue(WellspringVesselService.getPlayerUnlockedLevel(player) == 3,
                "All three Wellspring Advancement nodes must be awarded to the player");
        helper.succeed();
    }

    @GameTest
    public void selectedWellspringUnlocksOnlyTheSelectedNextLevel(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack vessel = new ItemStack(WellspringVesselItem.INSTANCE);
        player.getInventory().setItem(0, vessel);

        WellspringVesselService.recordExperience(player, 1_500);
        Identifier levelOne = Identifier.fromNamespaceAndPath(
                ArcaneVault.MOD_ID, "talent_tree/passive/resource/wellspring_1");
        Identifier levelTwo = Identifier.fromNamespaceAndPath(
                ArcaneVault.MOD_ID, "talent_tree/passive/resource/wellspring_2");
        Identifier levelThree = Identifier.fromNamespaceAndPath(
                ArcaneVault.MOD_ID, "talent_tree/passive/resource/wellspring_3");

        helper.assertTrue(!WellspringVesselService.unlockSelected(player, levelTwo),
                "A player must not skip Wellspring I and unlock Wellspring II directly");
        helper.assertTrue(WellspringVesselService.getStoredExperience(vessel) == 1_500,
                "A skipped-level request must not consume stored XP");
        helper.assertTrue(WellspringVesselService.unlockSelected(player, levelOne),
                "The selected Wellspring I node must unlock when its requirement is met");

        WellspringVesselService.recordExperience(player, 3_000);
        helper.assertTrue(!WellspringVesselService.unlockSelected(player, levelThree),
                "A player must not skip Wellspring II and unlock Wellspring III directly");
        helper.assertTrue(WellspringVesselService.unlockSelected(player, levelTwo),
                "The selected Wellspring II node must unlock after Wellspring I");

        WellspringVesselService.recordExperience(player, 5_500);
        helper.assertTrue(WellspringVesselService.unlockSelected(player, levelThree),
                "The selected Wellspring III node must unlock after Wellspring II");
        helper.assertTrue(WellspringVesselService.getPlayerUnlockedLevel(player) == 3,
                "Only the three sequentially selected levels should become completed");
        helper.succeed();
    }

    @GameTest
    public void selectedPlaceholderTalentCannotConsumeWellspringXp(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack vessel = new ItemStack(WellspringVesselItem.INSTANCE);
        player.getInventory().setItem(0, vessel);
        WellspringVesselService.recordExperience(player, 1_500);

        Identifier placeholder = Identifier.fromNamespaceAndPath(
                ArcaneVault.MOD_ID, "talent_tree/skill/offensive");
        helper.assertTrue(!WellspringVesselService.unlockSelected(player, placeholder),
                "A placeholder Talent without an implemented unlock path must be rejected");
        helper.assertTrue(WellspringVesselService.getStoredExperience(vessel) == 1_500,
                "Rejecting an unsupported Talent must preserve Vessel XP");
        helper.succeed();
    }

    @GameTest
    public void wellspringMultipliersPersistThroughAdvancementProgress(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack vessel = new ItemStack(WellspringVesselItem.INSTANCE);
        player.getInventory().setItem(0, vessel);

        WellspringVesselService.recordExperience(player, 1_500);
        helper.assertTrue(WellspringVesselService.unlock(player, 1), "Wellspring I must unlock");
        helper.assertTrue(WellspringVesselService.applyPlayerExperienceMultiplier(player, 10) == 20,
                "Wellspring I must double player XP awards");
        helper.assertTrue(WellspringVesselService.applyLeylineOrbMultiplier(player, 10) == 30,
                "Wellspring I must triple Leyline orb accounting");

        WellspringVesselService.recordExperience(player, 3_000);
        helper.assertTrue(WellspringVesselService.unlock(player, 2), "Wellspring II must unlock");
        helper.assertTrue(WellspringVesselService.applyPlayerExperienceMultiplier(player, 10) == 30,
                "Wellspring II must triple player XP awards");
        helper.assertTrue(WellspringVesselService.applyLeylineOrbMultiplier(player, 10) == 50,
                "Wellspring II must multiply Leyline orb accounting by five");

        WellspringVesselService.recordExperience(player, 5_500);
        helper.assertTrue(WellspringVesselService.unlock(player, 3), "Wellspring III must unlock");
        helper.assertTrue(WellspringVesselService.applyPlayerExperienceMultiplier(player, 10) == 40,
                "Wellspring III must quadruple player XP awards");
        helper.assertTrue(WellspringVesselService.applyLeylineOrbMultiplier(player, 10) == 70,
                "Wellspring III must multiply Leyline orb accounting by seven");
        helper.succeed();
    }

    @GameTest
    public void vesselCanBeDroppedAndRetainsItsProgress(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack vessel = new ItemStack(WellspringVesselItem.INSTANCE);
        player.getInventory().setItem(0, vessel);

        WellspringVesselService.recordExperience(player, 1_500);
        helper.assertTrue(WellspringVesselService.unlock(player, 1),
                "Wellspring I must unlock before testing persisted Vessel data");
        WellspringVesselService.recordExperience(player, 321);

        player.getInventory().setItem(0, ItemStack.EMPTY);
        ItemEntity dropped = player.drop(vessel, false, Prediction.SERVER_ONLY);
        helper.assertTrue(dropped != null, "The Wellspring Vessel must be allowed to drop");
        helper.assertTrue(WellspringVesselService.getStoredLevel(dropped.getItem()) == 1,
                "The dropped Vessel must preserve its unlocked level");
        helper.assertTrue(WellspringVesselService.getStoredExperience(dropped.getItem()) == 321,
                "The dropped Vessel must preserve its stored XP");

        ItemStack recovered = dropped.getItem().copy();
        helper.assertTrue(player.getInventory().add(recovered),
                "The dropped Wellspring Vessel must be recoverable into the player inventory");
        ItemStack recoveredVessel = ItemStack.EMPTY;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack candidate = player.getInventory().getItem(slot);
            if (candidate.is(WellspringVesselItem.INSTANCE)) {
                recoveredVessel = candidate;
                break;
            }
        }
        helper.assertTrue(!recoveredVessel.isEmpty()
                        && WellspringVesselService.getStoredLevel(recoveredVessel) == 1
                        && WellspringVesselService.getStoredExperience(recoveredVessel) == 321,
                "Recovering the dropped Vessel must preserve both level and stored XP");
        helper.succeed();
    }

    @GameTest
    public void wellspringUnlockRejectsInsufficientXpWithoutConsumingAnything(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack vessel = new ItemStack(WellspringVesselItem.INSTANCE);
        player.getInventory().setItem(0, vessel);
        WellspringVesselService.recordExperience(player, 1_499);

        helper.assertTrue(!WellspringVesselService.unlock(player, 1),
                "Wellspring I must remain locked below its exact XP threshold");
        helper.assertTrue(WellspringVesselService.getStoredExperience(vessel) == 1_499,
                "An unsuccessful unlock must not consume stored XP");
        helper.assertTrue(WellspringVesselService.getStoredLevel(vessel) == 0,
                "An unsuccessful unlock must not advance the Vessel level");
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
