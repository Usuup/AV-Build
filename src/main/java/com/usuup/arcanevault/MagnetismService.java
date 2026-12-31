package com.usuup.arcanevault;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

/** Magnetism is passive while any armor piece carries the Magnetism enchantment. */
public final class MagnetismService {
    public static final String MANUAL_DROP_TAG = "arcanevault:manual_drop";
    public static final double ITEM_PICKUP_EXTENSION = 1.5D;
    public static final double XP_FOLLOW_RANGE = 9.5D;

    private static final Map<ItemEntity, Boolean> MANUAL_DROPS =
            Collections.synchronizedMap(new WeakHashMap<>());

    private MagnetismService() {}

    /** Kept as an initializer hook for compatibility; no unlock packet or Talent is required. */
    public static void register() {}

    /** Legacy inventory helper; carrying the old Magnet item no longer activates Magnetism. */
    public static boolean hasMagnet(Player player) {
        if (player == null) return false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(MagnetismItems.MAGNET)) return true;
        }
        return false;
    }

    public static boolean isUnlocked(ServerPlayer player) {
        return player != null
                && CombatEnchantmentLevels.getArmorLevel(player, CombatEnchantmentKeys.MAGNETISM) > 0;
    }

    public static boolean isActive(ServerPlayer player) {
        return isUnlocked(player);
    }

    /** Legacy entry point now reports the passive equipped-enchantment state only. */
    public static boolean unlock(ServerPlayer player) {
        return isActive(player);
    }

    public static void markManualDrop(ItemEntity item) {
        MANUAL_DROPS.put(item, Boolean.TRUE);
    }

    public static void clearManualDrop(ItemEntity item) {
        MANUAL_DROPS.remove(item);
    }

    public static boolean isManualDrop(ItemEntity item) {
        return MANUAL_DROPS.containsKey(item);
    }

    public static boolean isWithinExtendedPickupRange(ItemEntity item, ServerPlayer player) {
        return !isManualDrop(item)
                && item.getBoundingBox().intersects(player.getBoundingBox().inflate(ITEM_PICKUP_EXTENSION));
    }

    public static double getXpFollowRange() {
        return XP_FOLLOW_RANGE;
    }
}
