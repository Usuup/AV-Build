package com.usuup.arcanevault;

import java.util.HashMap;
import java.util.Map;

/** Client-only presentation cache keyed by the current world's entity IDs. */
public final class GroundItemClumpClientCache {
    private static final Map<Integer, Integer> TOTALS = new HashMap<>();

    private GroundItemClumpClientCache() {}

    public static void update(int entityId, int total) {
        TOTALS.put(entityId, total <= 0 ? 0 : Math.min(GroundItemClumpService.MAX_CLUMP_COUNT, total));
    }

    public static Integer get(int entityId) { return TOTALS.get(entityId); }
    public static void remove(int entityId) { TOTALS.remove(entityId); }
    public static void clear() { TOTALS.clear(); }
    static int sizeForGameTest() { return TOTALS.size(); }
}
