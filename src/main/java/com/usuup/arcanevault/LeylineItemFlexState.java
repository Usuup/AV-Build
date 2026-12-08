package com.usuup.arcanevault;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Side-local cache of the server's active Leyline item IDs.
 * The server refreshes it from SavedData; clients receive snapshots over networking.
 */
public final class LeylineItemFlexState {
    private static volatile Set<String> supportedItemIds = Set.of();

    private LeylineItemFlexState() {
    }

    public static void update(Collection<String> itemIds) {
        TreeSet<String> normalized = new TreeSet<>();
        if (itemIds != null) {
            for (String itemId : itemIds) {
                if (itemId != null && !itemId.isBlank()) {
                    normalized.add(itemId);
                }
            }
        }
        supportedItemIds = Set.copyOf(normalized);
    }

    public static void clear() {
        supportedItemIds = Set.of();
    }

    public static boolean isSupportedStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return isSupportedItemId(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    public static boolean isSupportedItemId(String itemId) {
        return itemId != null && supportedItemIds.contains(itemId);
    }

    public static List<String> snapshot() {
        return supportedItemIds.stream().sorted().toList();
    }
}
