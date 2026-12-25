package com.usuup.arcanevault.client;

/** Pure wheel-normalization math retained for deterministic GameTests; not wired to TalentInterfaceScreen. */
public final class AdvancementZoomState {
    public static final float MIN_ZOOM = 0.5F;
    public static final float MAX_ZOOM = 1.6F;
    public static final float ZOOM_STEP = 0.1F;
    public static final double HORIZONTAL_WHEEL_PIXELS = 24.0D;

    private static float zoom = 1.0F;

    private AdvancementZoomState() {}

    public static float getZoom() { return zoom; }

    public static float step(int direction) {
        float next = zoom + (direction > 0 ? ZOOM_STEP : -ZOOM_STEP);
        zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, next));
        return zoom;
    }

    public static void setZoom(float value) {
        zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, value));
    }

    /** Prefer the native horizontal wheel amount; Shift+vertical-wheel is the fallback. */
    public static double horizontalWheelPixels(double horizontalAmount, double verticalAmount,
                                               boolean shiftDown) {
        double amount = horizontalAmount;
        if (amount == 0.0D && shiftDown) amount = verticalAmount;
        return amount * HORIZONTAL_WHEEL_PIXELS;
    }

    /** Converts screen-space pan distance into Advancement tree-space distance at the active zoom. */
    public static double toTreeScrollDelta(double screenPixels) {
        return screenPixels / zoom;
    }
}
