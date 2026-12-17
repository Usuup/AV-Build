package com.usuup.arcanevault;

public final class SamsaraClientState {
    private static boolean available;
    private static int karma;
    private static int cooldownTicks;
    private static boolean ready;

    private SamsaraClientState() {
    }

    public static void update(SamsaraStatusSyncPayload payload) {
        available = true;
        karma = Math.max(0, Math.min(OathstrikeService.SAMSARA_MAX_KARMA, payload.karma()));
        cooldownTicks = Math.max(0, payload.cooldownTicks());
        ready = payload.ready() && karma >= OathstrikeService.SAMSARA_MAX_KARMA && cooldownTicks == 0;
    }

    public static void clear() {
        available = false;
        karma = 0;
        cooldownTicks = 0;
        ready = false;
    }

    public static boolean isAvailable() {
        return available;
    }

    public static int getKarma() {
        return karma;
    }

    public static int getCooldownTicks() {
        return cooldownTicks;
    }

    public static boolean isReady() {
        return available && ready;
    }

    public static String formatStackLabel() {
        return "stack : " + karma + "/" + OathstrikeService.SAMSARA_MAX_KARMA;
    }

    public static String getTooltipStatusKey() {
        if (!available) return "tooltip.arcanevault.oathstrike.samsara.sync";
        if (ready) return "tooltip.arcanevault.oathstrike.samsara.ready";
        if (karma >= OathstrikeService.SAMSARA_MAX_KARMA && cooldownTicks > 0) return "tooltip.arcanevault.oathstrike.samsara.waiting";
        return "tooltip.arcanevault.oathstrike.samsara.charging";
    }
}
