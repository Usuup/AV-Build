package com.usuup.arcanevault;

public final class UtilityTalentProgressClientState {
    public record Snapshot(boolean available, int harvester, int smartMineSelector,
                           int timber, boolean ironAxe, int veinminer,
                           boolean ironPickaxe, int broadworkTalents, boolean broadworkTool) {
        public static Snapshot empty() {
            return new Snapshot(false, 0, 0, 0, false, 0, false, 0, false);
        }
    }

    private static volatile Snapshot snapshot = Snapshot.empty();
    private UtilityTalentProgressClientState() {}
    public static Snapshot get() { return snapshot; }
    public static void set(UtilityTalentProgressPayload payload) {
        snapshot = new Snapshot(true, payload.harvester(), payload.smartMineSelector(),
                payload.timber(), payload.ironAxe(), payload.veinminer(),
                payload.ironPickaxe(), payload.broadworkTalents(), payload.broadworkTool());
    }
    public static void clear() { snapshot = Snapshot.empty(); }
}
