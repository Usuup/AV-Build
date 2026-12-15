package com.usuup.arcanevault;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Narrow compatibility facade for the First Forging transaction.
 * The former 30/35-level prototype tiers are retired and are not used.
 */
public final class CustomAnvilTransaction {
    public static final int FIRST_FORGING_LEVEL_COST = OathboundService.FIRST_FORGING_XP_COST;

    private CustomAnvilTransaction() {
    }

    public static boolean isFirstForgingInput(ItemStack target, ItemStack heirloom) {
        return OathboundService.isEligibleSword(target)
                && !OathboundService.hasOathboundState(target)
                && OathboundService.isMarkedHeirloom(heirloom);
    }

    public static ItemStack createPreview(ItemStack target, ItemStack heirloom) {
        return OathboundService.isMarkedHeirloom(heirloom)
                ? OathboundService.createFirstForgingPreview(target)
                : ItemStack.EMPTY;
    }

    public static boolean canTake(ServerPlayer player, ItemStack target, ItemStack heirloom) {
        return OathboundService.canTakeFirstForging(player, target, heirloom);
    }

    public static boolean commit(ServerPlayer player, ItemStack target, ItemStack heirloom, ItemStack output) {
        return OathboundService.commitFirstForging(player, target, heirloom, output);
    }
}
