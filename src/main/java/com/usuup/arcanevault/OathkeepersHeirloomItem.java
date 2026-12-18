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
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import java.util.List;

/** Registered ArcaneVault First Forging catalyst. */
public final class OathkeepersHeirloomItem extends Item {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "oathkeepers_heirloom");
    private static final ResourceKey<Item> ITEM_KEY = ResourceKey.create(Registries.ITEM, ID);
    public static final OathkeepersHeirloomItem INSTANCE = Registry.register(
            BuiltInRegistries.ITEM, ID, new OathkeepersHeirloomItem(new Item.Properties().setId(ITEM_KEY).stacksTo(1).rarity(Rarity.EPIC)
                    .component(DataComponents.CUSTOM_NAME, Component.translatable("item.arcanevault.oathkeepers_heirloom").withStyle(ChatFormatting.GOLD).withItalic(false))
                    .component(DataComponents.LORE, new ItemLore(List.of(
                            Component.translatable("lore.arcanevault.oathkeepers_heirloom.1").withStyle(ChatFormatting.GRAY).withItalic(false),
                            Component.translatable("lore.arcanevault.oathkeepers_heirloom.2").withStyle(ChatFormatting.DARK_PURPLE).withItalic(false),
                            Component.translatable("lore.arcanevault.oathkeepers_heirloom.3").withStyle(ChatFormatting.GOLD).withItalic(false))))));
    private OathkeepersHeirloomItem(Item.Properties properties) { super(properties); }
    public static void register() {}
    public static ItemStack createStack() { return new ItemStack(INSTANCE); }
}