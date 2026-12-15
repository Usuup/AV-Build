package com.usuup.arcanevault;

public final class OathstrikeHudState {
    private static boolean visible;
    private static int charges;
    private static int maxCharges = 3;
    private static int refillTicks;
    private static int cooldownTicks;

    private OathstrikeHudState() {
    }

    public static void update(OathstrikeHudSyncPayload payload) {
        visible = payload.visible();
        maxCharges = Math.max(1, payload.maxCharges());
        charges = Math.max(0, Math.min(maxCharges, payload.charges()));
        refillTicks = Math.max(0, payload.refillTicks());
        cooldownTicks = Math.max(0, payload.cooldownTicks());
    }

    public static void clear() {
        visible = false;
        charges = 0;
        maxCharges = 3;
        refillTicks = 0;
        cooldownTicks = 0;
    }

    public static boolean isVisible() {
        return visible;
    }

    public static int getCharges() {
        return charges;
    }

    public static int getMaxCharges() {
        return maxCharges;
    }

    public static int getRefillTicks() {
        return refillTicks;
    }

    public static int getCooldownTicks() {
        return cooldownTicks;
    }
}
