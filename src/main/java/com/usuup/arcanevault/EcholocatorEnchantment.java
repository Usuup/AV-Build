package com.usuup.arcanevault;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
public final class EcholocatorEnchantment {
    public static final ResourceKey<Enchantment> KEY = ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "echolocator"));
    public static final int MAX_LEVEL = 3;
    private EcholocatorEnchantment() {}
    public static int getLevel(ItemStack stack) { return ArcaneVaultEnchantmentLevels.getLevel(stack, KEY); }
}
