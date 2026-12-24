package com.usuup.arcanevault;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

/** Formats the built-in floating item label without mutating ItemEntity customName. */
public final class GroundItemClumpLabelFormatter {
    public static final int NAME_COLOR_ARGB = 0xFFFFFFFF;
    public static final int COUNT_COLOR_ARGB = 0xFFFFAA00;
    public static final int FULL_BRIGHT = 0x00F000F0;
    public static final int LABEL_BACKGROUND_ARGB = 0x40000000;

    private GroundItemClumpLabelFormatter() {}

    public static boolean shouldDisplay(ItemEntity entity) {
        return entity != null && !entity.isRemoved() && !entity.getItem().isEmpty()
                && GroundItemClumpService.totalCount(entity) > 0;
    }

    public static Component format(ItemEntity entity) {
        if (!shouldDisplay(entity)) return null;
        ItemStack stack = entity.getItem();
        int total = GroundItemClumpService.totalCount(entity);
        return Component.literal(stack.getHoverName().getString())
                .withStyle(style -> style.withColor(TextColor.fromRgb(NAME_COLOR_ARGB & 0xFFFFFF)))
                .append(Component.literal(" x" + total)
                        .withStyle(style -> style.withColor(TextColor.fromRgb(COUNT_COLOR_ARGB & 0xFFFFFF))));
    }
}
