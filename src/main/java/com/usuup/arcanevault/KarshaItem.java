package com.usuup.arcanevault;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;

/** Ancient gold-coin placeholder for the initial ArcaneVault currency concept. */
public final class KarshaItem extends Item {
    public static final int MAX_STACK_SIZE = 256;
    public static final Identifier ID = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "karsha");
    private static final ResourceKey<Item> ITEM_KEY = ResourceKey.create(Registries.ITEM, ID);
    public static final KarshaItem INSTANCE = Registry.register(
            BuiltInRegistries.ITEM, ID, new KarshaItem(new Item.Properties()
                    .setId(ITEM_KEY).stacksTo(MAX_STACK_SIZE).rarity(Rarity.UNCOMMON)
                    .component(DataComponents.CUSTOM_NAME, Component.translatable("item.arcanevault.karsha")
                            .withStyle(ChatFormatting.GOLD))
                    .component(DataComponents.LORE, new ItemLore(List.of(
                            Component.translatable("lore.arcanevault.karsha.1").withStyle(ChatFormatting.GOLD),
                            Component.translatable("lore.arcanevault.karsha.2").withStyle(ChatFormatting.GRAY),
                            Component.translatable("lore.arcanevault.karsha.3").withStyle(ChatFormatting.DARK_GRAY))))));

    private KarshaItem(Item.Properties properties) { super(properties); }

    public static void register() {}

    public static ItemStack createStack(int count) {
        return new ItemStack(INSTANCE, Math.max(1, Math.min(MAX_STACK_SIZE, count)));
    }
}
