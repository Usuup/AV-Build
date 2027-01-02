package com.usuup.arcanevault;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class StrangerRngGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void strangerRngRollsStayInsideConfiguredBounds(GameTestHelper helper) {
        var range = StrangerRngController.DEFAULT.bodyScale();
        Random random = new Random(20270102L);
        for (int i = 0; i < 2_000; i++) {
            double value = range.roll(random);
            helper.assertTrue(Double.isFinite(value) && value >= range.min() && value <= range.max(),
                    "Every body-scale roll must remain inside its configured range.");
        }
        helper.assertTrue(range.clamp(Double.POSITIVE_INFINITY) == range.min(),
                "Non-finite values must resolve to the safe lower bound.");
        helper.succeed();
    }

    @GameTest
    public void strangerRngWeightedChoicesOnlyReturnConfiguredValues(GameTestHelper helper) {
        List<StrangerRngController.Weighted<String>> choices = List.of(
                new StrangerRngController.Weighted<>("near", 3),
                new StrangerRngController.Weighted<>("far", 1));
        Set<String> observed = new HashSet<>();
        Random random = new Random(991L);
        for (int i = 0; i < 500; i++) {
            observed.add(StrangerRngController.choose(random, choices));
        }
        helper.assertTrue(observed.contains("near") && observed.contains("far"),
                "Weighted selection must be able to return each configured option.");
        helper.assertTrue(observed.stream().allMatch(value -> value.equals("near") || value.equals("far")),
                "Weighted selection must never invent an option.");
        helper.succeed();
    }

    @GameTest
    public void strangerRngDamageBudgetClampsExtremeAndInvalidDamage(GameTestHelper helper) {
        double capped = StrangerRngController.boundedDamage(100.0D, 9.0D, 200.0D, 0.28D);
        helper.assertTrue(Math.abs(capped - 56.0D) < 1.0E-6D,
                "Damage must respect the configured target-health fraction cap.");
        helper.assertTrue(StrangerRngController.boundedDamage(20.0D, Double.NaN, 200.0D, 0.28D) == 0.0D,
                "A non-finite multiplier must not produce damage.");
        helper.assertTrue(StrangerRngController.boundedDamage(-5.0D, 1.0D, 200.0D, 0.28D) == 0.0D,
                "Negative base damage must not produce damage.");
        helper.succeed();
    }

    @GameTest
    public void strangerRngDefaultConfigHasValidAttackDistanceAndWeights(GameTestHelper helper) {
        var config = StrangerRngController.DEFAULT;
        helper.assertTrue(config.preferredAttackDistance().min() > 0.0D,
                "Preferred attack distance must be positive.");
        helper.assertTrue(config.longAttackReach().max() >= config.preferredAttackDistance().max(),
                "Long-range reach must cover the maximum preferred attack distance.");
        helper.assertTrue(!config.attackPatterns().isEmpty()
                        && !config.damageFamilies().isEmpty()
                        && !config.arenaEvents().isEmpty(),
                "Every weighted RNG category must have at least one option.");
        helper.assertTrue(config.incomingDamageMultiplier().min() == 0.2D
                        && config.incomingDamageMultiplier().max() == 2.5D,
                "Incoming damage variance must preserve its approved tuning bounds.");
        helper.succeed();
    }

    @GameTest
    public void strangerRngSeededRollsAreReproducible(GameTestHelper helper) {
        Random first = new Random(0x57A6E2L);
        Random second = new Random(0x57A6E2L);
        var config = StrangerRngController.DEFAULT;
        for (int i = 0; i < 256; i++) {
            double firstRange = config.longAttackReach().roll(first);
            double secondRange = config.longAttackReach().roll(second);
            var firstPattern = StrangerRngController.choose(first, config.attackPatterns());
            var secondPattern = StrangerRngController.choose(second, config.attackPatterns());
            helper.assertTrue(Double.doubleToLongBits(firstRange) == Double.doubleToLongBits(secondRange),
                    "Identical seeds must reproduce identical attack-distance rolls.");
            helper.assertTrue(firstPattern == secondPattern,
                    "Identical seeds must reproduce identical weighted attack choices.");
        }
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
