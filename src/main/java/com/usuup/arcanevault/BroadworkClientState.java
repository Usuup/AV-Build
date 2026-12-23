package com.usuup.arcanevault;

public final class BroadworkClientState {
    private static volatile boolean enabled;

    private BroadworkClientState() {}

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    public static void clear() {
        enabled = false;
    }
}
