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
        helper.assertTrue(StrangerRngController.CHARGE_INTERVAL_TICKS == 30
                        && StrangerRngController.WINDUP_TICKS == 40
                        && StrangerRngController.RESOLVE_TICKS == 10,
                "Charge, windup and resolve timings must remain fixed.");
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
