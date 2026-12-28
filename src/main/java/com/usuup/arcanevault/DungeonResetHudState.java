package com.usuup.arcanevault;
public final class DungeonResetHudState {
    private static boolean visible, checking, resetting;
    private static int depth = 1, points, requiredPoints = 1, exploredBlocks, requiredBlocks = 100;
    private static int checkingTicksRemaining, processedChunks, totalChunks;
    private DungeonResetHudState() { }
    public static void update(DungeonResetHudSyncPayload p) {
        visible = p.visible(); depth = Math.max(1, p.depth()); points = Math.max(0, p.points());
        requiredPoints = Math.max(1, p.requiredPoints()); requiredBlocks = Math.max(1, p.requiredBlocks());
        exploredBlocks = Math.max(0, Math.min(requiredBlocks, p.exploredBlocks()));
        checking = p.checking(); checkingTicksRemaining = Math.max(0, p.checkingTicksRemaining());
        resetting = p.resetting(); totalChunks = Math.max(0, p.totalChunks());
        processedChunks = Math.max(0, Math.min(totalChunks, p.processedChunks()));
    }
    public static void clear() {
        visible = false; checking = false; resetting = false; depth = 1; points = 0; requiredPoints = 1;
        exploredBlocks = 0; requiredBlocks = 100; checkingTicksRemaining = 0; processedChunks = 0; totalChunks = 0;
    }
    public static boolean isVisible() { return visible; }
    public static int depth() { return depth; }
    public static int points() { return points; }
    public static int requiredPoints() { return requiredPoints; }
    public static int exploredBlocks() { return exploredBlocks; }
    public static int requiredBlocks() { return requiredBlocks; }
    public static boolean isChecking() { return checking; }
    public static int checkingTicksRemaining() { return checkingTicksRemaining; }
    public static boolean isResetting() { return resetting; }
    public static int processedChunks() { return processedChunks; }
    public static int totalChunks() { return totalChunks; }
}
