package com.usuup.arcanevault;

import java.util.List;
import java.util.Objects;
import java.util.random.RandomGenerator;

/**
 * Central, deterministic and bounded randomization rules for The Stranger.
 *
 * Rolls are made on the server and should be stored for the duration of the
 * attack/encounter that consumes them. Do not call these helpers every render
 * frame or every entity tick.
 */
public final class StrangerRngController {
    public static final Config DEFAULT = new Config(
            new Range(0.60D, 1.80D),       // body scale
            new Range(0.20D, 2.50D),       // incoming damage multiplier
            new Range(0.40D, 1.80D),       // outgoing damage multiplier
            new Range(2.0D, 4.5D),         // preferred attack distance
            new Range(1.75D, 3.25D),       // close attack reach
            new Range(5.0D, 18.0D),        // long anomaly reach
            new Range(0.50D, 1.70D),       // movement speed multiplier
            new Range(0.50D, 2.00D),       // sound pitch
            new Range(0.70D, 1.30D),       // sound volume multiplier
            new Range(0.20D, 1.00D),       // arena visual intensity
            new Range(1.0D, 5.0D),         // sub-hit count, rounded
            new Range(8.0D, 20.0D),        // attack cooldown in ticks
            new Range(8.0D, 28.0D),        // attack windup in ticks
            new Range(6.0D, 18.0D),        // attack recovery in ticks
            new Range(1.0D, 3.0D),         // status duration in seconds
            new Range(1.0D, 4.0D),         // shield pressure duration in seconds
            0.28D,                          // maximum health fraction per attack window
            0.42D,                          // maximum health fraction per 10-tick burst
            List.of(
                    new Weighted<>(AttackPattern.CONTACT, 22),
                    new Weighted<>(AttackPattern.ARC, 24),
                    new Weighted<>(AttackPattern.REFLECTED_LINE, 18),
                    new Weighted<>(AttackPattern.FAN, 12),
                    new Weighted<>(AttackPattern.RING, 10),
                    new Weighted<>(AttackPattern.DELAYED_POINT, 14)),
            List.of(
                    new Weighted<>(DamageFamily.PHYSICAL, 35),
                    new Weighted<>(DamageFamily.PROJECTILE, 30),
                    new Weighted<>(DamageFamily.ELEMENTAL, 20),
                    new Weighted<>(DamageFamily.ENVIRONMENTAL, 12),
                    new Weighted<>(DamageFamily.ARMOR_PIERCING_MAGIC, 3)),
            List.of(
                    new Weighted<>(ArenaEvent.REFLECTION_SURGE, 30),
                    new Weighted<>(ArenaEvent.ASHEN_GUST, 22),
                    new Weighted<>(ArenaEvent.GRAVITY_WAVER, 14),
                    new Weighted<>(ArenaEvent.MARKED_GROUND, 20),
                    new Weighted<>(ArenaEvent.SHADOW_ECHO, 14)));

    private StrangerRngController() {}

    public record Range(double min, double max) {
        public Range {
            if (!Double.isFinite(min) || !Double.isFinite(max) || min > max) {
                throw new IllegalArgumentException("Invalid RNG range: " + min + ".." + max);
            }
        }

        public double roll(RandomGenerator random) {
            Objects.requireNonNull(random, "random");
            return min == max ? min : random.nextDouble(min, Math.nextUp(max));
        }

        public double clamp(double value) {
            if (!Double.isFinite(value)) return min;
            return Math.max(min, Math.min(max, value));
        }

        public int rollInt(RandomGenerator random) {
            return (int) Math.round(roll(random));
        }
    }

    public record Weighted<T>(T value, int weight) {
        public Weighted {
            Objects.requireNonNull(value, "weighted value");
            if (weight <= 0) throw new IllegalArgumentException("Weight must be positive");
        }
    }

    public record Config(
            Range bodyScale,
            Range incomingDamageMultiplier,
            Range outgoingDamageMultiplier,
            Range preferredAttackDistance,
            Range closeAttackReach,
            Range longAttackReach,
            Range movementSpeedMultiplier,
            Range soundPitch,
            Range soundVolumeMultiplier,
            Range arenaVisualIntensity,
            Range subHitCount,
            Range attackCooldownTicks,
            Range attackWindupTicks,
            Range attackRecoveryTicks,
            Range statusDurationSeconds,
            Range shieldPressureSeconds,
            double maxAttackWindowHealthFraction,
            double maxBurstHealthFraction,
            List<Weighted<AttackPattern>> attackPatterns,
            List<Weighted<DamageFamily>> damageFamilies,
            List<Weighted<ArenaEvent>> arenaEvents) {
        public Config {
            Objects.requireNonNull(bodyScale);
            Objects.requireNonNull(incomingDamageMultiplier);
            Objects.requireNonNull(outgoingDamageMultiplier);
            Objects.requireNonNull(preferredAttackDistance);
            Objects.requireNonNull(closeAttackReach);
            Objects.requireNonNull(longAttackReach);
            Objects.requireNonNull(movementSpeedMultiplier);
            Objects.requireNonNull(soundPitch);
            Objects.requireNonNull(soundVolumeMultiplier);
            Objects.requireNonNull(arenaVisualIntensity);
            Objects.requireNonNull(subHitCount);
            Objects.requireNonNull(attackCooldownTicks);
            Objects.requireNonNull(attackWindupTicks);
            Objects.requireNonNull(attackRecoveryTicks);
            Objects.requireNonNull(statusDurationSeconds);
            Objects.requireNonNull(shieldPressureSeconds);
            attackPatterns = List.copyOf(attackPatterns);
            damageFamilies = List.copyOf(damageFamilies);
            arenaEvents = List.copyOf(arenaEvents);
            if (!fraction(maxAttackWindowHealthFraction) || !fraction(maxBurstHealthFraction)
                    || maxAttackWindowHealthFraction <= 0.0D || maxBurstHealthFraction <= 0.0D) {
                throw new IllegalArgumentException("Damage budgets must be finite fractions in (0, 1].");
            }
            requireChoices(attackPatterns, "attack patterns");
            requireChoices(damageFamilies, "damage families");
            requireChoices(arenaEvents, "arena events");
            if (preferredAttackDistance.max() > longAttackReach.max()) {
                throw new IllegalArgumentException("Long attack reach must cover preferred attack distance.");
            }
        }
    }

    public enum AttackPattern {
        CONTACT, ARC, REFLECTED_LINE, FAN, RING, DELAYED_POINT
    }

    public enum DamageFamily {
        PHYSICAL, PROJECTILE, ELEMENTAL, ENVIRONMENTAL, ARMOR_PIERCING_MAGIC
    }

    public enum ArenaEvent {
        REFLECTION_SURGE, ASHEN_GUST, GRAVITY_WAVER, MARKED_GROUND, SHADOW_ECHO
    }

    public static <T> T choose(RandomGenerator random, List<Weighted<T>> choices) {
        Objects.requireNonNull(random, "random");
        requireChoices(choices, "choices");
        long total = 0L;
        for (Weighted<T> choice : choices) total = Math.addExact(total, choice.weight());
        long roll = random.nextLong(total);
        for (Weighted<T> choice : choices) {
            roll -= choice.weight();
            if (roll < 0L) return choice.value();
        }
        return choices.getLast().value();
    }

    public static double boundedDamage(double baseDamage, double multiplier,
                                       double targetMaxHealth, double healthFractionCap) {
        if (!Double.isFinite(baseDamage) || !Double.isFinite(multiplier)
                || !Double.isFinite(targetMaxHealth) || !Double.isFinite(healthFractionCap)
                || baseDamage <= 0.0D || targetMaxHealth <= 0.0D || healthFractionCap <= 0.0D) {
            return 0.0D;
        }
        double raw = baseDamage * Math.max(0.0D, multiplier);
        double cap = targetMaxHealth * Math.min(1.0D, healthFractionCap);
        return Math.max(0.0D, Math.min(raw, cap));
    }

    private static boolean fraction(double value) {
        return Double.isFinite(value) && value > 0.0D && value <= 1.0D;
    }

    private static <T> void requireChoices(List<Weighted<T>> choices, String name) {
        Objects.requireNonNull(choices, name);
        if (choices.isEmpty()) throw new IllegalArgumentException(name + " must not be empty.");
        for (Weighted<T> choice : choices) Objects.requireNonNull(choice, name + " entry");
    }
}
