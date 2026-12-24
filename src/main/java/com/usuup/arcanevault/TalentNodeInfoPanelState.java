package com.usuup.arcanevault;

/** Client UI state for the Talent node panel; pure state so it can be regression-tested by GameTests. */
public final class TalentNodeInfoPanelState {
    /** Compatibility mode for existing Talent panel state tests; the live panel now has one combined view. */
    public enum Mode { FULL_DESCRIPTION, REQUIREMENTS }

    private Mode mode;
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
        return update(nextNodeId, null, nextContentHeight, nextViewportHeight);
    }

    /** Retains the previous mode-aware overload for existing deterministic panel tests. */
    public boolean update(String nextNodeId, Mode nextMode, int nextContentHeight, int nextViewportHeight) {
        boolean changed = !java.util.Objects.equals(nodeId, nextNodeId)
                || (nextMode != null && mode != nextMode);
        if (changed) scrollOffset = 0;
        nodeId = nextNodeId;
        if (nextMode != null) mode = nextMode;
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
        mode = null;
        open = false;
        leftShiftKeyDown = false;
        leftShiftPressHandled = false;
        scrollOffset = contentHeight = viewportHeight = 0;
    }

    public boolean isOpen() { return open; }
    public boolean isActive() { return nodeId != null; }
    public String nodeId() { return nodeId; }
    public Mode mode() { return mode; }
    public int scrollOffset() { return scrollOffset; }
    public int contentHeight() { return contentHeight; }
    public int viewportHeight() { return viewportHeight; }
    public int maxScroll() { return TalentNodeInfoPanelLayout.maxScroll(contentHeight, viewportHeight); }
}
