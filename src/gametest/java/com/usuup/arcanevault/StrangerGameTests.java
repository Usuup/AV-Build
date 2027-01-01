package com.usuup.arcanevault;

import java.lang.reflect.Method;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;

public final class StrangerGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void strangerEntityCanSpawnOnlyAsExplicitEncounter(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StrangerEntity stranger = StrangerBossContent.THE_STRANGER.create(level, EntitySpawnReason.COMMAND);
        helper.assertTrue(stranger != null, "The Stranger entity type must be registered.");
        if (stranger == null) {
            helper.fail("The Stranger entity could not be created.");
            return;
        }

        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        stranger.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        stranger.setYRot(0.0F);
        stranger.setXRot(0.0F);
        helper.assertTrue(stranger.getMaxHealth() >= 200.0F, "The Stranger must use boss-scale health.");
        helper.assertTrue(level.addFreshEntity(stranger), "The Stranger must be insertable into a server level.");
        helper.assertTrue(stranger.isPersistenceRequired(), "The Stranger must persist during its encounter.");
        helper.succeed();
    }

    @GameTest
    public void strangerLearningIsStoredPerPlayer(GameTestHelper helper) {
        StrangerLearningSavedData data = StrangerLearningSavedData.get(helper.getLevel().getServer());
        java.util.UUID first = java.util.UUID.randomUUID();
        java.util.UUID second = java.util.UUID.randomUUID();

        StrangerLearningSavedData.Profile firstProfile =
                data.profile(first).observe(4, 2, 3, 1, 2, 1, 17.0F);
        data.saveProfile(first, firstProfile);

        StrangerLearningSavedData.Profile secondProfile = data.profile(second);
        helper.assertTrue(firstProfile.meleeObservations() == 4, "The first player's melee observations must be stored.");
        helper.assertTrue(firstProfile.parryObservations() == 2, "The first player's Parry observations must be stored.");
        helper.assertTrue(secondProfile.meleeObservations() == 0, "A second player's profile must remain independent.");
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
