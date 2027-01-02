package com.usuup.arcanevault;

import net.minecraft.util.RandomSource;

/** Bounded, server-side tuning for The Stranger's deliberate dash cycle. */
public final class StrangerRngController {
    public static final int CHARGE_INTERVAL_TICKS = 22;
    public static final int WINDUP_TICKS = 24;
    public static final int DASH_MIN_TICKS = 4;
    public static final int DASH_MAX_TICKS = 6;
    public static final int RESOLVE_TICKS = 10;
    public static final double MAX_DASH_DISTANCE = 12.0D;
    public static final double KEEP_DISTANCE_MIN = 3.0D;
    public static final double MELEE_RANGE = 2.65D;
    public static final int MELEE_COOLDOWN_TICKS = 20;
    public static final double MELEE_DAMAGE = 6.0D;
    public static final double KEEP_DISTANCE_MAX = 5.5D;
    public static final double DASH_DAMAGE = 7.0D;
    public static final double RESOLVE_DAMAGE = 4.5D;
    public static final double DASH_HIT_RADIUS = 0.55D;
    public static final double RESOLVE_HIT_RADIUS = 0.95D;

    private StrangerRngController() {}

    public enum Anomaly {
        PHYSICAL(0x38E8FF), FIRE(0xFF7A2F), MAGIC(0xB04CFF);
        private final int color;
        Anomaly(int color) { this.color = color; }
        public int color() { return color; }
    }

    public static Anomaly rollAnomaly(RandomSource random) {
        return Anomaly.values()[random.nextInt(Anomaly.values().length)];
    }

    public static int rollDashDuration(RandomSource random) {
        return DASH_MIN_TICKS + random.nextInt(DASH_MAX_TICKS - DASH_MIN_TICKS + 1);
    }
}
