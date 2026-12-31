package com.usuup.arcanevault;

import net.minecraft.ChatFormatting;

public enum EnchantmentUpgradeRarity {
    COMMON(1, "common", ChatFormatting.WHITE),
    UNCOMMON(2, "uncommon", ChatFormatting.GREEN),
    RARE(3, "rare", ChatFormatting.AQUA),
    EPIC(5, "epic", ChatFormatting.LIGHT_PURPLE),
    LEGENDARY(8, "legendary", ChatFormatting.GOLD),
    MYTHIC(12, "mythic", ChatFormatting.RED),
    UNIQUE(16, "unique", ChatFormatting.DARK_AQUA),
    CURSED(0, "cursed", ChatFormatting.DARK_RED);

    private final int baseIndex;
    private final String key;
    private final ChatFormatting color;

    EnchantmentUpgradeRarity(int baseIndex, String key, ChatFormatting color) {
        this.baseIndex = baseIndex;
        this.key = key;
        this.color = color;
    }

    public int baseIndex() { return baseIndex; }
    public String key() { return key; }
    public ChatFormatting color() { return color; }
    public String translationKey() { return "rarity.arcanevault." + key; }
    public boolean isUpgradeable() { return this != CURSED; }
}
