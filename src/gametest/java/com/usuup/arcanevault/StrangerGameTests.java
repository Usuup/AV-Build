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
                "The Stranger must not wear player armor.");
        helper.assertTrue(stranger.getMainHandItem().isEmpty() && stranger.getOffhandItem().isEmpty(),
                "The Stranger must not wield ordinary weapons.");
        helper.assertTrue(stranger.getStateId() == StrangerEntity.State.IDLE.ordinal()
                        && stranger.getChargeCount() == 0,
                "A new Stranger must start in IDLE with no charge.");
        helper.assertTrue(stranger.getAnomalyColor() == StrangerRngController.Anomaly.PHYSICAL.color(),
                "The default emissive color must be physical cyan.");
        helper.assertTrue(level.addFreshEntity(stranger), "The Stranger must be insertable into a server level.");
        helper.succeed();
    }

    @GameTest
    public void strangerCycleTuningMatchesApprovedFourStates(GameTestHelper helper) {
        helper.assertTrue(StrangerRngController.CHARGE_INTERVAL_TICKS == 30,
                "Charge must fill on a measured interval.");
        helper.assertTrue(StrangerRngController.WINDUP_TICKS == 40,
                "Windup must last exactly two seconds.");
        helper.assertTrue(StrangerRngController.DASH_MIN_TICKS == 4
                        && StrangerRngController.DASH_MAX_TICKS == 6,
                "Dash duration must stay between four and six ticks.");
        helper.assertTrue(StrangerRngController.RESOLVE_TICKS == 10,
                "Delayed anomaly resolve must last ten ticks.");
        helper.assertTrue(StrangerRngController.MAX_DASH_DISTANCE == 12.0D,
                "Dash distance must be capped at twelve blocks.");
        helper.assertTrue(StrangerEntity.State.values().length == 4
                        && StrangerEntity.State.IDLE.ordinal() == 0
                        && StrangerEntity.State.WINDUP.ordinal() == 1
                        && StrangerEntity.State.DASH.ordinal() == 2
                        && StrangerEntity.State.RESOLVE.ordinal() == 3,
                "Network state IDs must be IDLE/WINDUP/DASH/RESOLVE.");
        helper.succeed();
    }

    @GameTest
    public void strangerAnomalyRollHasOnlyThreeApprovedTypes(GameTestHelper helper) {
        java.util.Random random = new java.util.Random(20270102L);
        java.util.Set<StrangerRngController.Anomaly> observed = new java.util.HashSet<>();
        for (int i = 0; i < 300; i++) {
            observed.add(StrangerRngController.rollAnomaly(net.minecraft.util.RandomSource.create(random.nextLong())));
        }
        helper.assertTrue(observed.size() == 3, "Only physical, fire and magic anomalies may be selected.");
        helper.assertTrue(StrangerRngController.Anomaly.PHYSICAL.color() == 0x38E8FF
                        && StrangerRngController.Anomaly.FIRE.color() == 0xFF7A2F
                        && StrangerRngController.Anomaly.MAGIC.color() == 0xB04CFF,
                "Anomaly emissive colors must match the approved palette.");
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
                "A different boss must not clear the summoner's active slot.");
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
