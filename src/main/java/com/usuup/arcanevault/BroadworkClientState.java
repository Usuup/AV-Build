package com.usuup.arcanevault;

public final class BroadworkClientState {
    private static volatile boolean enabled;
    private static volatile BroadworkOrientationMode orientationMode = BroadworkOrientationMode.AUTO;
    private BroadworkClientState() {}
    public static boolean isEnabled() { return enabled; }
    public static BroadworkOrientationMode orientationMode() { return orientationMode; }
    public static void setState(boolean value, int modeId) {
        enabled = value;
        orientationMode = BroadworkOrientationMode.fromNetworkId(modeId);
    }
    public static void clear() {
        enabled = false;
        orientationMode = BroadworkOrientationMode.AUTO;
    }
}
