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

/** Boss reward dropped by The Stranger. */
public final class StrangerSigilItem extends Item {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "stranger_sigil");
    private static final ResourceKey<Item> ITEM_KEY = ResourceKey.create(Registries.ITEM, ID);
    public static final StrangerSigilItem INSTANCE = Registry.register(
            BuiltInRegistries.ITEM, ID, new StrangerSigilItem(new Item.Properties()
                    .setId(ITEM_KEY)
                    .stacksTo(16)
                    .rarity(Rarity.EPIC)
                    .component(DataComponents.CUSTOM_NAME,
                            Component.translatable("item.arcanevault.stranger_sigil")
                                    .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD))));

    private StrangerSigilItem(Item.Properties properties) { super(properties); }
    public static void register() {}
}