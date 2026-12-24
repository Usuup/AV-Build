package com.usuup.arcanevault;

public final class HoardholdClientState {
    private static volatile HoardholdProgressPayload snapshot;
    private static volatile HoardholdInventoryPayload inventorySnapshot;
    private HoardholdClientState() {}
    public static HoardholdProgressPayload get() { return snapshot; }
    public static void set(HoardholdProgressPayload payload) { snapshot = payload; }
    public static HoardholdInventoryPayload.Entry find(net.minecraft.world.item.ItemStack stack) {
        HoardholdInventoryPayload current = inventorySnapshot;
        return current == null ? null : current.find(stack);
    }
    public static HoardholdInventoryPayload inventory() { return inventorySnapshot; }
    public static void setInventory(HoardholdInventoryPayload payload) { inventorySnapshot = payload; }
    public static void clear() { snapshot = null; inventorySnapshot = null; }
}
