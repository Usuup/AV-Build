package com.usuup.arcanevault;

/** Deterministic node/mode scroll reset and viewport clamping state. */
public final class TalentNodeInfoPanelState {
    public enum Mode { FULL_DESCRIPTION, REQUIREMENTS }
    private String nodeId;
    private Mode mode;
    private int scrollOffset;
    private int contentHeight;
    private int viewportHeight;

    public boolean update(String nextNodeId, Mode nextMode, int nextContentHeight, int nextViewportHeight) {
        boolean changed = !java.util.Objects.equals(nodeId, nextNodeId) || mode != nextMode;
        if (changed) scrollOffset = 0;
        nodeId = nextNodeId;
        mode = nextMode;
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
        scrollOffset = contentHeight = viewportHeight = 0;
    }

    public boolean isActive() { return nodeId != null && mode != null; }
    public String nodeId() { return nodeId; }
    public Mode mode() { return mode; }
    public int scrollOffset() { return scrollOffset; }
    public int contentHeight() { return contentHeight; }
    public int viewportHeight() { return viewportHeight; }
    public int maxScroll() { return TalentNodeInfoPanelLayout.maxScroll(contentHeight, viewportHeight); }
}
