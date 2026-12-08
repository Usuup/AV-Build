package com.usuup.arcanevault;

import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;

public final class LeylineLoot {
    private static final ResourceKey<LootTable> ANCIENT_CITY = ResourceKey.create(
            Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath("minecraft", "chests/ancient_city")
    );

    private LeylineLoot() {
    }

    public static void register() {
        // One independent 15% Leyline-book roll for each Ancient City chest table generation.
        LootTableEvents.MODIFY_DROPS.register(LeylineLoot::addAncientCityBook);
    }

    private static void addAncientCityBook(
            Holder<LootTable> table,
            LootContext context,
            java.util.List<ItemStack> drops) {
        if (!table.is(ANCIENT_CITY) || context.getRandom().nextFloat() >= 0.15F) {
            return;
        }

        Holder<Enchantment> leyline = context.getLevel().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(LeylineEnchantment.KEY);

        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        ItemEnchantments.Mutable storedEnchantments =
                new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        storedEnchantments.set(leyline, 1);
        book.set(DataComponents.STORED_ENCHANTMENTS, storedEnchantments.toImmutable());
        drops.add(book);
    }
}
