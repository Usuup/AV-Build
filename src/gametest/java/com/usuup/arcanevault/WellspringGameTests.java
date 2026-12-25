package com.usuup.arcanevault;

import java.lang.reflect.Method;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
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
    public void offhandWellspringVesselUsesSharedLookupAndUnlocksAtExactCost(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack vessel = new ItemStack(WellspringVesselItem.INSTANCE);
        player.setItemInHand(InteractionHand.OFF_HAND, vessel);

        helper.assertTrue(WellspringVesselService.findVessel(player) == vessel,
                "The shared Vessel lookup must find the same ItemStack in the off-hand");
        WellspringVesselService.recordExperience(player, 1_500);
        helper.assertTrue(WellspringVesselService.getStoredExperience(vessel) == 1_500,
                "An off-hand Vessel must collect the exact Wellspring I XP cost");
        helper.assertTrue(WellspringVesselService.findVessel(player) == vessel,
                "The shared lookup must return the same off-hand Vessel after XP component updates");

        helper.assertTrue(WellspringVesselService.unlock(player, wellspringNodeId(1)),
                "Wellspring I must unlock from an off-hand Vessel containing exactly 1,500 XP");
        helper.assertTrue(WellspringVesselService.getStoredLevel(vessel) == 1,
                "The off-hand Vessel must retain Wellspring level I");
        helper.assertTrue(WellspringVesselService.getStoredExperience(vessel) == 0,
                "Unlocking Wellspring I must consume exactly 1,500 XP from the off-hand Vessel");
        helper.assertTrue(player.getOffhandItem() == vessel,
                "Unlocking must keep the Wellspring Vessel in the off-hand");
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
            helper.assertTrue(WellspringVesselService.unlock(player, wellspringNodeId(level)),
                    "Wellspring level " + level + " must unlock when its XP threshold is met");
            helper.assertTrue(WellspringVesselService.getStoredLevel(vessel) == level,
                    "The Vessel must retain the unlocked level");
            helper.assertTrue(WellspringVesselService.getStoredExperience(vessel) == 0,
                    "The required XP must be consumed and the Vessel progress reset");
            helper.assertTrue(!vessel.isEmpty(),
                    "Unlocking a Wellspring level must not consume the Vessel item");
        }

        helper.assertTrue(WellspringVesselService.getPlayerUnlockedLevel(player) == 3,
                "All three Wellspring Advancement nodes must be awarded to the player");
        helper.succeed();
    }

    @GameTest
    public void alveusUnlockConsumesExactlyThreeThousandVesselXp(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack vessel = new ItemStack(WellspringVesselItem.INSTANCE);
        player.getInventory().setItem(0, vessel);

        WellspringVesselService.recordExperience(player, 1_500);
        helper.assertTrue(WellspringVesselService.unlock(player, wellspringNodeId(1)),
                "Wellspring I must unlock before the Vessel can accumulate the Alveus cost");

        WellspringVesselService.recordExperience(player, 2_999);
        helper.assertTrue(!WellspringVesselService.unlockAlveus(player),
                "Alveus must remain locked with one XP less than its 3,000 XP cost");
        helper.assertTrue(WellspringVesselService.getStoredExperience(vessel) == 2_999,
                "An unsuccessful Alveus unlock must not consume Vessel XP");

        WellspringVesselService.recordExperience(player, 1);
        helper.assertTrue(WellspringVesselService.unlockAlveus(player),
                "Alveus must unlock when the Wellspring Vessel contains exactly 3,000 XP");
        helper.assertTrue(WellspringVesselService.getStoredExperience(vessel) == 0,
                "Alveus must consume exactly 3,000 XP from the existing Vessel reserve");
        helper.assertTrue(WellspringVesselService.isAlveusUnlocked(player),
                "Alveus unlock must award its single Advancement node");
        helper.assertTrue(!vessel.isEmpty(),
                "Unlocking Alveus must not consume the Wellspring Vessel");
        helper.succeed();
    }

    @GameTest
    public void vesselAccumulatesAlveusUnlockXpAfterWellspringThree(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack vessel = new ItemStack(WellspringVesselItem.INSTANCE);
        player.getInventory().setItem(0, vessel);

        for (int level = 1; level <= 3; level++) {
            WellspringVesselService.recordExperience(
                    player, WellspringVesselService.requiredExperience(level));
            helper.assertTrue(WellspringVesselService.unlock(player, wellspringNodeId(level)),
                    "Wellspring level " + level + " must unlock");
        }

        WellspringVesselService.recordExperience(player, 3_000);
        helper.assertTrue(WellspringVesselService.getStoredExperience(vessel) == 3_000,
                "After Wellspring III, the same Vessel must accumulate XP for Alveus");
        helper.assertTrue(WellspringVesselService.unlockAlveus(player),
                "The Alveus unlock must remain obtainable after Wellspring III");
        helper.assertTrue(WellspringVesselService.getStoredExperience(vessel) == 0,
                "The post-Wellspring XP reserve must be consumed by Alveus");
        helper.succeed();
    }

    @GameTest
    public void wellspringMultipliersPersistThroughAdvancementProgress(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack vessel = new ItemStack(WellspringVesselItem.INSTANCE);
        player.getInventory().setItem(0, vessel);

        WellspringVesselService.recordExperience(player, 1_500);
        helper.assertTrue(WellspringVesselService.unlock(player, wellspringNodeId(1)), "Wellspring I must unlock");
        helper.assertTrue(WellspringVesselService.applyPlayerExperienceMultiplier(player, 10) == 20,
                "Wellspring I must double player XP awards");
        helper.assertTrue(WellspringVesselService.applyLeylineOrbMultiplier(player, 10) == 30,
                "Wellspring I must triple Leyline orb accounting");

        WellspringVesselService.recordExperience(player, 3_000);
        helper.assertTrue(WellspringVesselService.unlock(player, wellspringNodeId(2)), "Wellspring II must unlock");
        helper.assertTrue(WellspringVesselService.applyPlayerExperienceMultiplier(player, 10) == 30,
                "Wellspring II must triple player XP awards");
        helper.assertTrue(WellspringVesselService.applyLeylineOrbMultiplier(player, 10) == 50,
                "Wellspring II must multiply Leyline orb accounting by five");

        WellspringVesselService.recordExperience(player, 5_500);
        helper.assertTrue(WellspringVesselService.unlock(player, wellspringNodeId(3)), "Wellspring III must unlock");
        helper.assertTrue(WellspringVesselService.applyPlayerExperienceMultiplier(player, 10) == 40,
                "Wellspring III must quadruple player XP awards");
        helper.assertTrue(WellspringVesselService.applyLeylineOrbMultiplier(player, 10) == 70,
                "Wellspring III must multiply Leyline orb accounting by seven");
        helper.succeed();
    }

    @GameTest
    public void vesselCanBeManuallyDroppedWithoutLosingStoredXp(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack vessel = new ItemStack(WellspringVesselItem.INSTANCE);
        player.getInventory().setItem(0, vessel);
        WellspringVesselService.recordExperience(player, 725);

        ItemEntity dropped = player.drop(vessel.copy(), false, Prediction.SERVER_ONLY);
        helper.assertTrue(dropped != null,
                "The Wellspring Vessel must be manually droppable");
        helper.assertTrue(dropped.getItem().is(WellspringVesselItem.INSTANCE),
                "The dropped entity must contain the Wellspring Vessel");
        helper.assertTrue(WellspringVesselService.getStoredExperience(dropped.getItem()) == 725,
                "Dropping the Vessel must preserve its stored XP");
        helper.succeed();
    }

    @GameTest
    public void wellspringUnlockRejectsInsufficientXpWithoutConsumingAnything(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack vessel = new ItemStack(WellspringVesselItem.INSTANCE);
        player.getInventory().setItem(0, vessel);
        WellspringVesselService.recordExperience(player, 1_499);

        helper.assertTrue(!WellspringVesselService.unlock(player, wellspringNodeId(1)),
                "Wellspring I must remain locked below its exact XP threshold");
        helper.assertTrue(WellspringVesselService.getStoredExperience(vessel) == 1_499,
                "An unsuccessful unlock must not consume stored XP");
        helper.assertTrue(WellspringVesselService.getStoredLevel(vessel) == 0,
                "An unsuccessful unlock must not advance the Vessel level");
        helper.succeed();
    }

    private static String wellspringNodeId(int level) {
        return "arcanevault:talent_tree/passive/resource/wellspring_" + level;
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
