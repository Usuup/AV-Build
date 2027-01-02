package com.usuup.arcanevault;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;

/** Independent combat enchantments split out of the legacy Oathstrike enchantment. */
public final class CombatEnchantmentKeys {
    public static final ResourceKey<Enchantment> STRIKE = key("strike");
    public static final ResourceKey<Enchantment> IAIDO = key("iaido");
    public static final ResourceKey<Enchantment> SWIRL = key("swirl");
    public static final ResourceKey<Enchantment> AFTERIMAGE = key("afterimage");
    public static final ResourceKey<Enchantment> BASTION = key("bastion");
    public static final ResourceKey<Enchantment> SAMSARA = key("samsara");
    public static final ResourceKey<Enchantment> BROADWORK = key("broadwork");
    public static final ResourceKey<Enchantment> MAGNETISM = key("magnetism");

    private CombatEnchantmentKeys() { }

    private static ResourceKey<Enchantment> key(String path) {
        return ResourceKey.create(Registries.ENCHANTMENT,
                Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, path));
    }
}
