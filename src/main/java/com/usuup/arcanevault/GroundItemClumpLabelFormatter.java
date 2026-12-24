package com.usuup.arcanevault;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** Builds the built-in crosshair-only label without mutating ItemEntity custom names. */
public final class GroundItemClumpLabelFormatter {
    private GroundItemClumpLabelFormatter() {}

    public static boolean shouldDisplay(ItemEntity entity, boolean targeted, double distanceToCameraSq) {
        if (entity == null || !targeted || entity.getCustomName() != null || !GroundItemClumpService.isEnabled()) {
            return false;
        }
        ItemStack stack = entity.getItem();
        return !stack.isEmpty() && stack.getMaxStackSize() > 1
                && GroundItemClumpService.totalCount(entity) > stack.getMaxStackSize()
                && distanceToCameraSq < 64.0D * 64.0D;
    }

    public static Component format(ItemEntity entity) {
        if (entity == null || entity.getCustomName() != null || entity.getItem().isEmpty()) return null;
        ItemStack stack = entity.getItem();
        int total = GroundItemClumpService.totalCount(entity);
        if (stack.getMaxStackSize() <= 1 || total <= stack.getMaxStackSize()) return null;
        Component itemName = stack.getHoverName();
        return Component.literal(itemName.getString()).withStyle(ChatFormatting.WHITE)
                .append(Component.literal(" x" + total).withStyle(ChatFormatting.GOLD));
    }
}
