package com.usuup.arcanevault;

/** Client-side copy of the current menu's server-authoritative slot capacity. */
public final class RiftvaultClientState {
    private static int capacity;
    private RiftvaultClientState() {}
    public static void setCapacity(int value) { capacity = Math.max(0, Math.min(63, value)); }
    public static int capacity() { return capacity; }
    public static void clear() { capacity = 0; }
}
