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
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.Rarity;

import java.util.List;

public final class EnchantmentUpgradeItems {
    public static final Item COMMON_TILE = registerTile("upgrade_tile_common", EnchantmentUpgradeRarity.COMMON);
    public static final Item UNCOMMON_TILE = registerTile("upgrade_tile_uncommon", EnchantmentUpgradeRarity.UNCOMMON);
    public static final Item RARE_TILE = registerTile("upgrade_tile_rare", EnchantmentUpgradeRarity.RARE);
    public static final Item EPIC_TILE = registerTile("upgrade_tile_epic", EnchantmentUpgradeRarity.EPIC);
    public static final Item LEGENDARY_TILE = registerTile("upgrade_tile_legendary", EnchantmentUpgradeRarity.LEGENDARY);
    public static final Item MYTHIC_TILE = registerTile("upgrade_tile_mythic", EnchantmentUpgradeRarity.MYTHIC);
    public static final Item UNIQUE_TILE = registerTile("upgrade_tile_unique", EnchantmentUpgradeRarity.UNIQUE);

    public static final Item AZURE_INGOT = registerMaterial("azure_ingot", Rarity.UNCOMMON);
    public static final Item CRIMSON_INGOT = registerMaterial("crimson_ingot", Rarity.RARE);
    public static final Item REFINED_AZURE_INGOT = registerMaterial("refined_azure_ingot", Rarity.EPIC);

    private EnchantmentUpgradeItems() { }

    private static Item registerTile(String path, EnchantmentUpgradeRarity rarity) {
        Identifier id = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, path);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        Component lore = Component.translatable("item.arcanevault.upgrade_tile.rarity",
                Component.translatable(rarity.translationKey())).withStyle(rarity.color());
        return Registry.register(BuiltInRegistries.ITEM, id, new Item(new Item.Properties()
                .setId(key).stacksTo(64).rarity(Rarity.RARE)
                .component(DataComponents.CUSTOM_NAME, Component.translatable("item.arcanevault.upgrade_tile"))
                .component(DataComponents.LORE, new ItemLore(List.of(lore)))));
    }

    private static Item registerMaterial(String path, Rarity rarity) {
        Identifier id = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, path);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        return Registry.register(BuiltInRegistries.ITEM, id,
                new Item(new Item.Properties().setId(key).stacksTo(64).rarity(rarity)));
    }

    public static Item tile(EnchantmentUpgradeRarity rarity) {
        return switch (rarity) {
            case COMMON -> COMMON_TILE;
            case UNCOMMON -> UNCOMMON_TILE;
            case RARE -> RARE_TILE;
            case EPIC -> EPIC_TILE;
            case LEGENDARY -> LEGENDARY_TILE;
            case MYTHIC -> MYTHIC_TILE;
            case UNIQUE -> UNIQUE_TILE;
            case CURSED -> null;
        };
    }

    public static void register() { }
}
