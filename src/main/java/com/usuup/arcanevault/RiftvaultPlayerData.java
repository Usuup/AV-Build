package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;

/** Persistent per-player vanilla ItemStack slots for Riftvault. */
public record RiftvaultPlayerData(List<ItemStack> slots) {
    public static final Codec<RiftvaultPlayerData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.CODEC.listOf().optionalFieldOf("slots", List.of()).forGetter(RiftvaultPlayerData::slots)
    ).apply(instance, RiftvaultPlayerData::new));

    public RiftvaultPlayerData {
        ArrayList<ItemStack> copy = new ArrayList<>();
        if (slots != null) for (ItemStack stack : slots) copy.add(stack == null ? ItemStack.EMPTY : stack.copy());
        slots = List.copyOf(copy);
    }

    public static RiftvaultPlayerData empty() { return new RiftvaultPlayerData(List.of()); }

    /** Converts every legacy drawer count into ordinary vanilla-sized stacks without loss. */
    public static RiftvaultPlayerData migrate(List<HoardholdPlayerData.Drawer> legacyDrawers, int level) {
        ArrayList<ItemStack> migrated = new ArrayList<>();
        if (legacyDrawers != null) for (HoardholdPlayerData.Drawer drawer : legacyDrawers) {
            if (drawer == null || drawer.item().isEmpty() || drawer.count() <= 0) continue;
            ItemStack template = drawer.item();
            int remaining = drawer.count();
            int max = Math.max(1, template.getMaxStackSize());
            while (remaining > 0) {
                int amount = Math.min(max, remaining);
                migrated.add(template.copyWithCount(amount));
                remaining -= amount;
            }
        }
        int capacity = Math.max(0, Math.min(7, level)) * 9;
        while (migrated.size() < capacity) migrated.add(ItemStack.EMPTY);
        // Do not truncate legacy contents if they exceed the currently unlocked capacity.
        return new RiftvaultPlayerData(migrated);
    }

    public int itemCount() {
        return slots.stream().filter(stack -> !stack.isEmpty()).mapToInt(ItemStack::getCount).sum();
    }
}