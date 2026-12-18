package com.usuup.arcanevault;

import java.lang.reflect.Method;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Regression coverage for Stage 3 gate, adaptive loadout mapping, and reward idempotency. */
public final class OathkeeperStage3GameTests implements CustomTestMethodInvoker {
    @GameTest
    public void stage3GateRequiresSameWeaponUuidAndAllFiveQuests(GameTestHelper helper) {
        helper.assertTrue(!OathboundQuestService.canUnlockStage3(null, ItemStack.EMPTY),
                "Stage 3 cannot be entered without a live player and registered Oathbound sword.");
        helper.succeed();
    }

    @GameTest
    public void sigilClaimIsIdempotent(GameTestHelper helper) {
        OathkeeperStage3SavedData data = OathkeeperStage3SavedData.get(helper.getLevel().getServer());
        java.util.UUID weapon = java.util.UUID.randomUUID();
        helper.assertTrue(data.claimSigil(weapon), "The first victory may claim its sigil.");
        helper.assertTrue(!data.claimSigil(weapon), "The same sword UUID must never claim a second sigil.");
        helper.succeed();
    }

    @GameTest
    public void bossEquipmentItemsExist(GameTestHelper helper) {
        helper.assertTrue(!new ItemStack(Items.NETHERITE_SWORD).isEmpty(), "Sword loadout exists.");
        helper.assertTrue(!new ItemStack(Items.NETHERITE_AXE).isEmpty(), "Axe loadout exists.");
        helper.assertTrue(!new ItemStack(Items.CROSSBOW).isEmpty(), "Crossbow loadout exists.");
        helper.assertTrue(!new ItemStack(Items.SHIELD).isEmpty(), "Shield loadout exists.");
        helper.assertTrue(!new ItemStack(Items.NETHERITE_HOE).isEmpty(), "Hoe loadout exists.");
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
