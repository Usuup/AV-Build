package com.usuup.arcanevault;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Distinct, non-stackable crafting ingredient; ordinary Echo Shards cannot match it. */
public final class DamagedHeirloomItem extends Item {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "damaged_heirloom");
    public static final String MARKER = "arcanevault:damaged_heirloom";
    private static final ResourceKey<Item> ITEM_KEY = ResourceKey.create(Registries.ITEM, ID);
    public static final DamagedHeirloomItem INSTANCE = Registry.register(
            BuiltInRegistries.ITEM, ID,
            new DamagedHeirloomItem(new Item.Properties().setId(ITEM_KEY).stacksTo(1)));

    private DamagedHeirloomItem(Item.Properties properties) { super(properties); }
    public static void register() { /* Static initialization registers the item. */ }

    public static ItemStack createStack() {
        ItemStack stack = new ItemStack(INSTANCE);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(MARKER, true));
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Damaged Heirloom"));
        return stack;
    }

    public static boolean isDamagedHeirloom(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.is(INSTANCE);
    }
}
