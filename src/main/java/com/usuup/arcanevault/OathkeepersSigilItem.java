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
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import java.util.List;
import java.util.UUID;

/** Non-stackable, owner- and weapon-bound Stage 3 reward. */
public final class OathkeepersSigilItem extends Item {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "oathkeepers_sigil");
    public static final String MARKER = "arcanevault:oathkeeper_sigil";
    private static final ResourceKey<Item> ITEM_KEY = ResourceKey.create(Registries.ITEM, ID);
    public static final OathkeepersSigilItem INSTANCE = Registry.register(
            BuiltInRegistries.ITEM, ID, new OathkeepersSigilItem(new Item.Properties().setId(ITEM_KEY).stacksTo(1).rarity(Rarity.EPIC)
                    .component(DataComponents.CUSTOM_NAME, Component.translatable("item.arcanevault.oathkeepers_sigil").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD).withItalic(false))
                    .component(DataComponents.LORE, new ItemLore(List.of(
                            Component.translatable("lore.arcanevault.oathkeepers_sigil.1").withStyle(ChatFormatting.LIGHT_PURPLE).withItalic(false),
                            Component.translatable("lore.arcanevault.oathkeepers_sigil.2").withStyle(ChatFormatting.GRAY).withItalic(false),
                            Component.translatable("lore.arcanevault.oathkeepers_sigil.3").withStyle(ChatFormatting.GOLD).withItalic(false))))));
    private OathkeepersSigilItem(Item.Properties properties) { super(properties); }
    public static void register() {}
    public static ItemStack createStack(UUID weapon, UUID owner) {
        ItemStack stack = new ItemStack(INSTANCE);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putBoolean(MARKER, true);
            tag.putString("OathboundWeaponUUID", weapon.toString());
            tag.putString("OathboundOwnerUUID", owner.toString());
        });
        stack.set(DataComponents.CUSTOM_NAME, Component.translatable("item.arcanevault.oathkeepers_sigil")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD).withItalic(false));
        stack.set(DataComponents.LORE, new ItemLore(List.of(
                Component.translatable("lore.arcanevault.oathkeepers_sigil.1").withStyle(ChatFormatting.LIGHT_PURPLE).withItalic(false),
                Component.translatable("lore.arcanevault.oathkeepers_sigil.2").withStyle(ChatFormatting.GRAY).withItalic(false),
                Component.translatable("lore.arcanevault.oathkeepers_sigil.3").withStyle(ChatFormatting.GOLD).withItalic(false))));
        return stack;
    }
    public static boolean isBoundSigil(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.is(INSTANCE)) return false;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBooleanOr(MARKER, false);
    }
}