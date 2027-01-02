package com.usuup.arcanevault;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;

public final class StrangerRngGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void strangerAnomalyAndDashRollsStayBounded(GameTestHelper helper) {
        RandomSource random = RandomSource.create(20270102L);
        Set<StrangerRngController.Anomaly> anomalies = new HashSet<>();
        for (int i = 0; i < 1_000; i++) {
            anomalies.add(StrangerRngController.rollAnomaly(random));
            int duration = StrangerRngController.rollDashDuration(random);
            helper.assertTrue(duration >= 4 && duration <= 6,
                    "Every dash duration must stay in the configured four-to-six tick range.");
        }
        helper.assertTrue(anomalies.size() == 3,
                "The controller must only choose physical, fire or magic anomalies.");
        helper.succeed();
    }

    @GameTest
    public void strangerCycleConstantsAreStableAndReproducible(GameTestHelper helper) {
        RandomSource first = RandomSource.create(0x57A6E2L);
        RandomSource second = RandomSource.create(0x57A6E2L);
        for (int i = 0; i < 256; i++) {
            helper.assertTrue(StrangerRngController.rollAnomaly(first)
                            == StrangerRngController.rollAnomaly(second),
                    "Identical server RNG seeds must reproduce anomaly choices.");
            helper.assertTrue(StrangerRngController.rollDashDuration(first)
                            == StrangerRngController.rollDashDuration(second),
                    "Identical server RNG seeds must reproduce dash durations.");
        }
        helper.assertTrue(StrangerRngController.CHARGE_INTERVAL_TICKS == 22
                        && StrangerRngController.WINDUP_TICKS == 24
                        && StrangerRngController.RESOLVE_TICKS == 10,
                "Updated charge, windup and resolve timings must remain fixed.");
        helper.succeed();
    }

    @GameTest
    public void strangerAnomalyColorsAndDamageTuningAreValid(GameTestHelper helper) {
        helper.assertTrue(StrangerRngController.Anomaly.PHYSICAL.color() == 0x38E8FF,
                "Physical anomaly must use electric cyan.");
        helper.assertTrue(StrangerRngController.Anomaly.FIRE.color() == 0xFF7A2F,
                "Fire anomaly must use ember orange.");
        helper.assertTrue(StrangerRngController.Anomaly.MAGIC.color() == 0xB04CFF,
                "Magic anomaly must use deep violet.");
        helper.assertTrue(StrangerRngController.DASH_DAMAGE > 0.0D
                        && StrangerRngController.RESOLVE_DAMAGE > 0.0D,
                "Dash and delayed anomaly damage must be positive and bounded constants.");
        helper.succeed();
    }

    @GameTest
    public void strangerAnomalySelectionDoesNotAddExtraCombatStates(GameTestHelper helper) {
        helper.assertTrue(StrangerEntity.State.values().length == 4,
                "Anomaly selection must not add hidden combat states.");
        helper.assertTrue(StrangerEntity.State.IDLE.ordinal() == 0
                        && StrangerEntity.State.WINDUP.ordinal() == 1
                        && StrangerEntity.State.DASH.ordinal() == 2
                        && StrangerEntity.State.RESOLVE.ordinal() == 3,
                "The state IDs must remain stable for client synchronization.");
        helper.assertTrue(StrangerRngController.MAX_DASH_DISTANCE <= 12.0D,
                "No selected dash may exceed twelve blocks.");
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
