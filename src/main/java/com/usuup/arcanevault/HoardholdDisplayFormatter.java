package com.usuup.arcanevault;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import java.util.List;
public final class HoardholdDisplayFormatter {
    private HoardholdDisplayFormatter() {}
    public static List<Component> formatTooltip(ItemStack stack, HoardholdInventoryPayload.Entry entry) {
        if (stack == null || stack.isEmpty() || entry == null || entry.storedCount() <= 0) return List.of();
        int base = Math.max(1, stack.getMaxStackSize());
        int total = entry.totalCount();
        int stacks = (total + base - 1) / base;
        return List.of(
                Component.literal("Total Items : " + total + "/" + entry.maximum()).withStyle(ChatFormatting.GRAY),
                Component.literal("Total stack : " + stacks + " [" + stack.getCount() + "/" + base + "]").withStyle(ChatFormatting.GRAY));
    }
    public static String formatHud(HoardholdInventoryPayload.Entry entry) {
        return entry == null || entry.storedCount() <= 0 ? "" : "Total : " + entry.totalCount() + "/" + entry.maximum();
    }
    public static int lungeAlignedHudY(int guiHeight) { return ArcaneVaultHudLayout.getLungeHudY(guiHeight); }
    public static int centeredHudX(int guiWidth, int textWidth) { return (guiWidth - textWidth) / 2; }
}
