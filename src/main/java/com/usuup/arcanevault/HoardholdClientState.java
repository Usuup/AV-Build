package com.usuup.arcanevault;

public final class HoardholdClientState {
    private static volatile HoardholdProgressPayload snapshot;
    private HoardholdClientState() {}
    public static HoardholdProgressPayload get() { return snapshot; }
    public static void set(HoardholdProgressPayload payload) { snapshot = payload; }
    public static void clear() { snapshot = null; }
}
