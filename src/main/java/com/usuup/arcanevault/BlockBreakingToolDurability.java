package com.usuup.arcanevault;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Shared main-hand durability guard for block-breaking selection modes.
 *
 * Timber, Veinminer, and future selectors such as SMS should use this helper.
 * Harvester intentionally does not: harvesting crops must not damage its Hoe.
 */
public final class BlockBreakingToolDurability {
    private BlockBreakingToolDurability() {
    }

    /**
     * Cancels the vanilla trigger break when an active block-breaking mode is
     * holding a damageable tool with only its final durability point remaining.
     */
    public static boolean cancelTriggerBreakAtLastDurability(
            ServerPlayer player, ItemStack held, boolean activeBlockBreakingMode) {
        if (!activeBlockBreakingMode || player == null || held == null
                || player.isCreative() || !held.isDamageableItem()) {
            return false;
        }

        if (remainingDurability(held) > 1) return false;

        player.inventoryMenu.broadcastChanges();
        return true;
    }

    /**
     * Reads the live main-hand stack on every queue step. A job must stop if
     * the player changed tools or the active tool has reached one durability.
     */
    public static boolean canContinueChain(ServerPlayer player, ItemStack expectedTool) {
        if (!isActiveMainHandTool(player, expectedTool)) return false;
        return hasDurabilityForAnotherBlock(player.getMainHandItem());
    }

    /** Mode-agnostic identity check for a selector's active main-hand tool. */
    public static boolean isActiveMainHandTool(ServerPlayer player, ItemStack expectedTool) {
        if (player == null || expectedTool == null || expectedTool.isEmpty()) return false;
        ItemStack active = player.getMainHandItem();
        return !active.isEmpty() && active == expectedTool;
    }

    /** Stack-only durability check, also useful for preview eligibility. */
    public static boolean hasDurabilityForAnotherBlock(ItemStack tool) {
        return tool != null && !tool.isEmpty()
                && (!tool.isDamageableItem() || remainingDurability(tool) > 1);
    }

    /**
     * Applies one block's normal durability event. The backup is captured
     * immediately before hurtAndBreak so Unbreaking and Penchant still observe
     * the ordinary damage pipeline. If that event would destroy the tool, the
     * backup is restored at one remaining durability and the chain must stop.
     *
     * @return true only when the same active tool can safely process another block
     */
    public static boolean damageAfterBlock(
            ServerLevel level, ServerPlayer player, ItemStack expectedTool, int damageAmount) {
        if (damageAmount <= 0) {
            throw new IllegalArgumentException("Block durability damage must be positive");
        }
        if (!canContinueChain(player, expectedTool)) return false;

        ItemStack tool = player.getMainHandItem();
        if (!tool.isDamageableItem()) return true;

        ItemStack backup = tool.copy();
        tool.hurtAndBreak(damageAmount, level, player,
                brokenItem -> player.onEquippedItemBroken(brokenItem, EquipmentSlot.MAINHAND));

        if (tool.isEmpty() || (tool.isDamageableItem()
                && tool.getDamageValue() >= tool.getMaxDamage())) {
            backup.setDamageValue(Math.max(0, backup.getMaxDamage() - 1));
            PenchantProgressIntegration.preserveBrokenToolProgress(backup, damageAmount, player);
            player.setItemSlot(EquipmentSlot.MAINHAND, backup);
            return false;
        }

        ItemStack activeAfterDamage = player.getMainHandItem();
        return activeAfterDamage == tool && hasDurabilityForAnotherBlock(activeAfterDamage);
    }

    /** Call in a selector job's finally block, including early-stop paths. */
    public static void finishJob(ServerPlayer player) {
        if (player != null) player.inventoryMenu.broadcastChanges();
    }

    public static int remainingDurability(ItemStack tool) {
        return tool == null || tool.isEmpty() || !tool.isDamageableItem()
                ? Integer.MAX_VALUE
                : tool.getMaxDamage() - tool.getDamageValue();
    }
}
