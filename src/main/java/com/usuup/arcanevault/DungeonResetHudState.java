package com.usuup.arcanevault;
public final class DungeonResetHudState {
    private static boolean visible;
    private static int processedChunks;
    private static int totalChunks;
    private DungeonResetHudState() { }
    public static void update(DungeonResetHudSyncPayload payload) {
        visible = payload.visible();
        totalChunks = Math.max(0, payload.totalChunks());
        processedChunks = Math.max(0, Math.min(totalChunks, payload.processedChunks()));
    }
    public static void clear() { visible = false; processedChunks = 0; totalChunks = 0; }
    public static boolean isVisible() { return visible; }
    public static int processedChunks() { return processedChunks; }
    public static int totalChunks() { return totalChunks; }
}
