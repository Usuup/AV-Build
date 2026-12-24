package com.usuup.arcanevault;

/**
 * Shared fixed geometry for ArcaneVault's segmented Quarry and Leyline HUD bars.
 *
 * <p>Progress changes only the filled portion of each segment. It never changes
 * the number of visible segments or the total bar width.</p>
 */
public final class ArcaneVaultHudLayout {
    public static final int BAR_SEGMENT_COUNT = 16;
    public static final int BAR_SEGMENT_WIDTH = 6;
    public static final int BAR_SEGMENT_HEIGHT = 6;
    public static final int BAR_SEGMENT_GAP = 1;
    public static final int LUNGE_ACTION_BAR_OFFSET = 82;

    private ArcaneVaultHudLayout() {
    }

    public static int getLungeHudY(int guiHeight) { return guiHeight - LUNGE_ACTION_BAR_OFFSET; }

    public static int getBarWidth() {
        return BAR_SEGMENT_COUNT * BAR_SEGMENT_WIDTH
                + (BAR_SEGMENT_COUNT - 1) * BAR_SEGMENT_GAP;
    }
}
