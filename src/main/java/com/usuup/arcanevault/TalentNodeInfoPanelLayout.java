package com.usuup.arcanevault;

import net.minecraft.network.chat.Component;
import java.util.List;

/** Pure layout/state math for the Talent node information panel; safe for server GameTests. */
public final class TalentNodeInfoPanelLayout {
    public static final int DEFAULT_WIDTH = 168;
    public static final int DEFAULT_HEIGHT = 96;
    public static final int OUTER_MARGIN = 4;
    public static final int INNER_PADDING = 6;
    public static final int HEADER_HEIGHT = 24;
    public static final int SCROLLBAR_WIDTH = 4;
    public static final int LINE_HEIGHT = 9;

    private TalentNodeInfoPanelLayout() {}

    public record Bounds(int panelX, int panelY, int panelWidth, int panelHeight,
                         int anchorRight, int anchorBottom,
                         int viewportX, int viewportY, int viewportWidth, int viewportHeight,
                         int scrollbarX) {
        public int contentWidth() { return viewportWidth; }
        public int panelRight() { return panelX + panelWidth; }
        public int panelBottom() { return panelY + panelHeight; }
        public boolean containsViewport(double x, double y) {
            return x >= viewportX && y >= viewportY
                    && x < viewportX + viewportWidth && y < viewportY + viewportHeight;
        }
    }

    /** Right and bottom edges remain anchored; constrained growth moves only left/up. */
    public static Bounds compute(int insideLeft, int insideTop, int insideWidth, int insideHeight) {
        int frameWidth = Math.max(1, insideWidth);
        int frameHeight = Math.max(1, insideHeight);
        int marginX = Math.min(OUTER_MARGIN, Math.max(0, (frameWidth - 1) / 2));
        int marginY = Math.min(OUTER_MARGIN, Math.max(0, (frameHeight - 1) / 2));
        int width = Math.min(DEFAULT_WIDTH, Math.max(1, frameWidth - marginX * 2));
        int height = Math.min(DEFAULT_HEIGHT, Math.max(1, frameHeight - marginY * 2));
        int anchorRight = insideLeft + Math.min(frameWidth - marginX, DEFAULT_WIDTH + marginX);
        int anchorBottom = insideTop + frameHeight - marginY;
        int x = Math.max(insideLeft + marginX, anchorRight - width);
        int y = Math.max(insideTop + marginY, anchorBottom - height);
        int viewportX = x + Math.min(INNER_PADDING, Math.max(0, width - 1));
        int viewportY = y + Math.min(HEADER_HEIGHT, Math.max(0, height - 1));
        int viewportWidth = Math.max(1, width - Math.min(
                INNER_PADDING * 2 + SCROLLBAR_WIDTH + 2, Math.max(0, width - 1)));
        int viewportHeight = Math.max(1, height - Math.min(
                HEADER_HEIGHT + INNER_PADDING, Math.max(0, height - 1)));
        int scrollbarX = x + Math.max(0, width - INNER_PADDING - 2);
        return new Bounds(x, y, width, height, anchorRight, anchorBottom,
                viewportX, viewportY, viewportWidth, viewportHeight, scrollbarX);
    }

    public static int maxScroll(int contentHeight, int viewportHeight) {
        return Math.max(0, contentHeight - Math.max(0, viewportHeight));
    }

    public static int clampScroll(int offset, int contentHeight, int viewportHeight) {
        return Math.max(0, Math.min(maxScroll(contentHeight, viewportHeight), offset));
    }

    @FunctionalInterface
    public interface TextSplitter<T> {
        List<T> split(Component component, int maxWidth);
    }

    /** Runtime passes Font::split; text is always wrapped to the inner viewport width. */
    public static <T> List<T> wrap(Component component, int viewportWidth, TextSplitter<T> splitter) {
        return List.copyOf(splitter.split(component, Math.max(1, viewportWidth)));
    }
}
