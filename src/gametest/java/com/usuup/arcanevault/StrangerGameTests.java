package com.usuup.arcanevault;

import java.lang.reflect.Method;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Monster;

public final class StrangerGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void strangerIsAnIndependentBossWithoutPlayerEquipment(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StrangerEntity stranger = StrangerBossContent.THE_STRANGER.create(level, EntitySpawnReason.COMMAND);
        helper.assertTrue(stranger != null, "The Stranger entity type must be registered.");
        if (stranger == null) { helper.fail("The Stranger entity could not be created."); return; }
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        stranger.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        helper.assertTrue(stranger.getClass().getSuperclass() == Monster.class,
                "The Stranger must use its dedicated Monster base.");
        helper.assertTrue(stranger.getMaxHealth() >= 200.0F, "The Stranger must use boss-scale health.");
        helper.assertTrue(stranger.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
                        && stranger.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
                        && stranger.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
                        && stranger.getItemBySlot(EquipmentSlot.FEET).isEmpty(),
                "The Stranger must not copy or wear player armor.");
        helper.assertTrue(stranger.getMainHandItem().isEmpty() && stranger.getOffhandItem().isEmpty(),
                "The Stranger must not copy or wield player weapons.");
        helper.assertTrue(level.addFreshEntity(stranger), "The Stranger must be insertable into a server level.");
        helper.assertTrue(stranger.isPersistenceRequired(), "The Stranger must persist during its encounter.");
        helper.succeed();
    }

    @GameTest
    public void strangerTransitionsThroughAllEncounterPhases(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StrangerEntity stranger = StrangerBossContent.THE_STRANGER.create(level, EntitySpawnReason.COMMAND);
        helper.assertTrue(stranger != null, "The Stranger must be constructible.");
        if (stranger == null) { helper.fail("The Stranger could not be created."); return; }
        stranger.setHealth(120.0F);
        stranger.updatePhase(level);
        helper.assertTrue(stranger.getPhase() == StrangerEntity.Phase.ANOMALY,
                "The middle health band must enter the Anomaly phase.");
        stranger.setHealth(60.0F);
        stranger.updatePhase(level);
        helper.assertTrue(stranger.getPhase() == StrangerEntity.Phase.TRUE_STRANGER,
                "The final health band must enter the True Stranger phase.");
        helper.succeed();
    }

    @GameTest
    public void strangerEncounterRegistryPersistsAndClearsOnDespawn(GameTestHelper helper) {
        java.util.UUID summoner = java.util.UUID.randomUUID();
        java.util.UUID boss = java.util.UUID.randomUUID();
        StrangerEncounterSavedData original = new StrangerEncounterSavedData();
        original.register(summoner, boss);
        StrangerEncounterSavedData restored = StrangerEncounterSavedData.fromEncoded(original.encode());
        helper.assertTrue(restored.activeBoss(summoner).equals(boss),
                "An active encounter must survive SavedData serialization.");
        restored.clear(summoner, java.util.UUID.randomUUID());
        helper.assertTrue(restored.hasActive(summoner),
                "A different boss must not clear the summoner's active encounter.");
        restored.clear(summoner, boss);
        helper.assertTrue(!restored.hasActive(summoner),
                "The matching boss must clear its active encounter record.");

        ServerLevel level = helper.getLevel();
        StrangerEntity stranger = StrangerBossContent.THE_STRANGER.create(level, EntitySpawnReason.COMMAND);
        helper.assertTrue(stranger != null, "The Stranger must be constructible for lifecycle validation.");
        if (stranger == null) { helper.fail("The Stranger could not be created."); return; }
        java.util.UUID activeSummoner = java.util.UUID.randomUUID();
        stranger.setSummonerId(activeSummoner);
        helper.assertTrue(level.addFreshEntity(stranger), "The Stranger must enter the level.");
        StrangerEncounterSavedData live = StrangerEncounterSavedData.get(level.getServer());
        live.register(activeSummoner, stranger.getUUID());
        stranger.discard();
        helper.assertTrue(!live.hasActive(activeSummoner),
                "Discarding an encounter entity must release the summoner's active slot.");
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
