package com.usuup.arcanevault.client;

/** Client-only zoom state shared by the vanilla Advancement screen and tab Mixins. */
public final class AdvancementZoomState {
    public static final float MIN_ZOOM = 0.5F;
    public static final float MAX_ZOOM = 1.6F;
    public static final float ZOOM_STEP = 0.1F;

    private static float zoom = 1.0F;

    private AdvancementZoomState() {
    }

    public static float getZoom() {
        return zoom;
    }

    public static float step(int direction) {
        float next = zoom + (direction > 0 ? ZOOM_STEP : -ZOOM_STEP);
        zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, next));
        return zoom;
    }

    public static void setZoom(float value) {
        zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, value));
    }
}
