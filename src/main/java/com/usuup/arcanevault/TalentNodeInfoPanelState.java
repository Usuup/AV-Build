package com.usuup.arcanevault;

/** Client UI state for the Talent node panel; pure state so it can be regression-tested by GameTests. */
public final class TalentNodeInfoPanelState {
    private String nodeId;
    private boolean open;
    private boolean leftShiftKeyDown;
    private boolean leftShiftPressHandled;
    private int scrollOffset;
    private int contentHeight;
    private int viewportHeight;

    /** Toggles once per physical Left Shift press; key repeat events are ignored. */
    public boolean pressLeftShift() {
        if (leftShiftKeyDown) return leftShiftPressHandled;
        leftShiftKeyDown = true;
        open = !open;
        leftShiftPressHandled = true;
        return true;
    }

    public void releaseLeftShift() {
        leftShiftKeyDown = false;
        leftShiftPressHandled = false;
    }

    public void toggle() {
        open = !open;
    }

    public void close() {
        open = false;
    }

    /** A newly hovered node always starts at the top of its own details. */
    public boolean update(String nextNodeId, int nextContentHeight, int nextViewportHeight) {
        boolean changed = !java.util.Objects.equals(nodeId, nextNodeId);
        if (changed) scrollOffset = 0;
        nodeId = nextNodeId;
        contentHeight = Math.max(0, nextContentHeight);
        viewportHeight = Math.max(0, nextViewportHeight);
        scrollOffset = TalentNodeInfoPanelLayout.clampScroll(scrollOffset, contentHeight, viewportHeight);
        return changed;
    }

    public int scrollBy(int pixels) {
        scrollOffset = TalentNodeInfoPanelLayout.clampScroll(scrollOffset + pixels, contentHeight, viewportHeight);
        return scrollOffset;
    }

    public void clear() {
        nodeId = null;
        open = false;
        leftShiftKeyDown = false;
        leftShiftPressHandled = false;
        scrollOffset = contentHeight = viewportHeight = 0;
    }

    public boolean isOpen() { return open; }
    public boolean isActive() { return nodeId != null; }
    public String nodeId() { return nodeId; }
    public int scrollOffset() { return scrollOffset; }
    public int contentHeight() { return contentHeight; }
    public int viewportHeight() { return viewportHeight; }
    public int maxScroll() { return TalentNodeInfoPanelLayout.maxScroll(contentHeight, viewportHeight); }
}
