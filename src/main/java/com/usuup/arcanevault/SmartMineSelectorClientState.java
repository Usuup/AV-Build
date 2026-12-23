package com.usuup.arcanevault;

public final class SmartMineSelectorClientState {
    private static volatile boolean enabled;

    private SmartMineSelectorClientState() {}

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
