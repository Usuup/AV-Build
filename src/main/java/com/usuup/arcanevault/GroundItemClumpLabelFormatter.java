package com.usuup.arcanevault;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** Formats the separate built-in label; never reads or mutates ItemEntity customName. */
public final class GroundItemClumpLabelFormatter {
    private GroundItemClumpLabelFormatter() {}

    public static boolean shouldDisplay(ItemEntity entity) {
        if (entity == null || entity.isRemoved() || !GroundItemClumpService.isEnabled()) return false;
        ItemStack stack = entity.getItem();
        return !stack.isEmpty() && stack.getMaxStackSize() > 1
                && GroundItemClumpService.totalCount(entity) > stack.getMaxStackSize();
    }

    public static Component format(ItemEntity entity) {
        if (!shouldDisplay(entity)) return null;
        ItemStack stack = entity.getItem();
        int total = GroundItemClumpService.totalCount(entity);
        MutableComponent itemName = Component.literal(stack.getHoverName().getString()).withStyle(ChatFormatting.WHITE);
        return itemName.append(Component.literal(" x" + total).withStyle(ChatFormatting.GOLD));
    }
}
