package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;

/** Persistent personal Riftvault slots; capacity is derived from Talent Tree advancements. */
public record RiftvaultPlayerData(List<ItemStack> slots) {
    public static final Codec<RiftvaultPlayerData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("slots", List.of()).forGetter(RiftvaultPlayerData::slots)
    ).apply(instance, RiftvaultPlayerData::new));

    public RiftvaultPlayerData {
        ArrayList<ItemStack> copy = new ArrayList<>();
        if (slots != null) for (ItemStack stack : slots) copy.add(stack == null ? ItemStack.EMPTY : stack.copy());
        slots = List.copyOf(copy);
    }

    public static RiftvaultPlayerData empty() { return new RiftvaultPlayerData(List.of()); }

    public RiftvaultPlayerData withCapacity(int capacity) {
        int target = Math.max(0, Math.min(63, capacity));
        ArrayList<ItemStack> resized = new ArrayList<>(slots.subList(0, Math.min(slots.size(), target)));
        while (resized.size() < target) resized.add(ItemStack.EMPTY);
        return new RiftvaultPlayerData(resized);
    }

    public int itemCount() {
        return slots.stream().filter(stack -> !stack.isEmpty()).mapToInt(ItemStack::getCount).sum();
    }
}
