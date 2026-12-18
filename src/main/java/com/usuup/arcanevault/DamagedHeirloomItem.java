package com.usuup.arcanevault;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import java.util.List;

/** Distinct, non-stackable crafting ingredient; ordinary Echo Shards cannot match it. */
public final class DamagedHeirloomItem extends Item {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "damaged_heirloom");
    public static final String MARKER = "arcanevault:damaged_heirloom";
    private static final ResourceKey<Item> ITEM_KEY = ResourceKey.create(Registries.ITEM, ID);
    public static final DamagedHeirloomItem INSTANCE = Registry.register(
            BuiltInRegistries.ITEM, ID,
            new DamagedHeirloomItem(new Item.Properties().setId(ITEM_KEY).stacksTo(1).rarity(Rarity.RARE)
                    .component(DataComponents.CUSTOM_NAME, Component.translatable("item.arcanevault.damaged_heirloom").withStyle(ChatFormatting.AQUA).withItalic(false))
                    .component(DataComponents.LORE, new ItemLore(List.of(
                            Component.translatable("lore.arcanevault.damaged_heirloom.1").withStyle(ChatFormatting.GRAY).withItalic(false),
                            Component.translatable("lore.arcanevault.damaged_heirloom.2").withStyle(ChatFormatting.GRAY).withItalic(false),
                            Component.translatable("lore.arcanevault.damaged_heirloom.3").withStyle(ChatFormatting.GOLD).withItalic(false))))));

    private DamagedHeirloomItem(Item.Properties properties) { super(properties); }
    public static void register() { /* Static initialization registers the item. */ }

    public static ItemStack createStack() {
        ItemStack stack = new ItemStack(INSTANCE);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(MARKER, true));
        stack.set(DataComponents.CUSTOM_NAME, Component.translatable("item.arcanevault.damaged_heirloom")
                .withStyle(ChatFormatting.AQUA)
                .withStyle(style -> style.withItalic(false)));
        stack.set(DataComponents.LORE, new ItemLore(List.of(
                Component.translatable("lore.arcanevault.damaged_heirloom.1")
                        .withStyle(ChatFormatting.GRAY).withStyle(style -> style.withItalic(false)),
                Component.translatable("lore.arcanevault.damaged_heirloom.2")
                        .withStyle(ChatFormatting.GRAY).withStyle(style -> style.withItalic(false)),
                Component.translatable("lore.arcanevault.damaged_heirloom.3")
                        .withStyle(ChatFormatting.GOLD).withStyle(style -> style.withItalic(false))
        )));
        return stack;
    }

    public static boolean isDamagedHeirloom(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.is(INSTANCE);
    }
}
