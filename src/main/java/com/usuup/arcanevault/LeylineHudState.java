package com.usuup.arcanevault;

public final class LeylineHudState {
    private static boolean visible;
    private static int bank;
    private static int capacity;
    private static int remainder;

    private LeylineHudState() {
    }

    public static void update(LeylineSyncPayload payload) {
        visible = payload.visible();
        bank = Math.max(0, payload.bank());
        capacity = Math.max(0, payload.capacity());
        remainder = Math.max(0, Math.min(14, payload.remainder()));
    }

    public static void clear() {
        visible = false;
        bank = 0;
        capacity = 0;
        remainder = 0;
    }

    public static boolean isVisible() {
        return visible;
    }

    public static int getBank() {
        return bank;
    }

    public static int getCapacity() {
        return capacity;
    }

    public static int getRemainder() {
        return remainder;
    }
}
