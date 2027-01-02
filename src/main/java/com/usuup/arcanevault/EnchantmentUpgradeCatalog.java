package com.usuup.arcanevault;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** Central recipe/cost catalogue. Adding an enchantment requires data here, not a new transaction path. */
public final class EnchantmentUpgradeCatalog {
    public enum EquipmentFamily {
        ALL_DAMAGEABLE(path -> path.endsWith("_sword") || path.endsWith("_pickaxe") || path.endsWith("_axe")
                || path.endsWith("_shovel") || path.endsWith("_hoe") || path.endsWith("_helmet")
                || path.endsWith("_chestplate") || path.endsWith("_leggings") || path.endsWith("_boots")
                || path.endsWith("_spear") || path.equals("elytra") || path.equals("bow")
                || path.equals("crossbow") || path.equals("trident") || path.equals("mace")
                || path.equals("fishing_rod") || path.equals("shield") || path.equals("flint_and_steel")
                || path.equals("shears") || path.equals("brush") || path.equals("carrot_on_a_stick")
                || path.equals("warped_fungus_on_a_stick")),
        ARMOR(path -> path.endsWith("_helmet") || path.endsWith("_chestplate")
                || path.endsWith("_leggings") || path.endsWith("_boots") || path.equals("elytra")),
        HELMET(path -> path.endsWith("_helmet")),
        BOOTS(path -> path.endsWith("_boots")),
        LEGGINGS(path -> path.endsWith("_leggings")),
        SWORD(path -> path.endsWith("_sword")),
        SWORD_OR_AXE(path -> path.endsWith("_sword") || path.endsWith("_axe")),
        TOOLS(path -> path.endsWith("_pickaxe") || path.endsWith("_axe")
                || path.endsWith("_shovel") || path.endsWith("_hoe")),
        BOW(path -> path.equals("bow")),
        CROSSBOW(path -> path.equals("crossbow")),
        TRIDENT(path -> path.equals("trident")),
        SPEAR(path -> path.endsWith("_spear")),
        MACE(path -> path.equals("mace")),
        FISHING_ROD(path -> path.equals("fishing_rod")),
        SHIELD(path -> path.equals("shield")),
        ELYTRA(path -> path.equals("elytra"));

        private final Predicate<String> pathMatcher;
        EquipmentFamily(Predicate<String> pathMatcher) { this.pathMatcher = pathMatcher; }

        Ingredient ingredient() {
            Item[] items = BuiltInRegistries.ITEM.stream().filter(item -> {
                String path = BuiltInRegistries.ITEM.getKey(item).getPath();
                return pathMatcher.test(path);
            }).toArray(Item[]::new);
            if (items.length == 0) throw new IllegalStateException("No items found for Enchantment Upgrade family " + this);
            return Ingredient.of(items);
        }
    }

    public record Definition(ResourceKey<Enchantment> key, int maxLevel, EnchantmentUpgradeRarity rarity,
                             EquipmentFamily family, boolean locked, String materialLabel) { }

    private static final Map<ResourceKey<Enchantment>, Definition> DEFINITIONS = new LinkedHashMap<>();
    private static boolean registered;

    private EnchantmentUpgradeCatalog() { }

    public static void register() {
        if (registered) return;
        registered = true;

        // Vanilla Java 26.3 catalogue (43 enchantments).
        add("minecraft", "aqua_affinity", 1, EnchantmentUpgradeRarity.UNCOMMON, EquipmentFamily.HELMET, Ingredient.of(Items.PRISMARINE_CRYSTALS), false);
        add("minecraft", "bane_of_arthropods", 5, EnchantmentUpgradeRarity.UNCOMMON, EquipmentFamily.SWORD_OR_AXE, Ingredient.of(MagnetismItems.CRIMSON_CRYSTAL), false);
        add("minecraft", "blast_protection", 4, EnchantmentUpgradeRarity.UNCOMMON, EquipmentFamily.ARMOR, Ingredient.of(MagnetismItems.AZURE_CRYSTAL), false);
        add("minecraft", "breach", 4, EnchantmentUpgradeRarity.EPIC, EquipmentFamily.MACE, Ingredient.of(EnchantmentUpgradeItems.CRIMSON_INGOT), false);
        add("minecraft", "channeling", 1, EnchantmentUpgradeRarity.EPIC, EquipmentFamily.TRIDENT, Ingredient.of(Items.PRISMARINE_CRYSTALS), false);
        add("minecraft", "curse_of_binding", 1, EnchantmentUpgradeRarity.CURSED, EquipmentFamily.ARMOR, Ingredient.of(Items.AMETHYST_SHARD), true);
        add("minecraft", "curse_of_vanishing", 1, EnchantmentUpgradeRarity.CURSED, EquipmentFamily.ALL_DAMAGEABLE, Ingredient.of(Items.AMETHYST_SHARD), true);
        add("minecraft", "density", 5, EnchantmentUpgradeRarity.RARE, EquipmentFamily.MACE, Ingredient.of(EnchantmentUpgradeItems.CRIMSON_INGOT), false);
        add("minecraft", "depth_strider", 3, EnchantmentUpgradeRarity.RARE, EquipmentFamily.BOOTS, Ingredient.of(Items.PRISMARINE_CRYSTALS), false);
        add("minecraft", "efficiency", 5, EnchantmentUpgradeRarity.COMMON, EquipmentFamily.TOOLS, Ingredient.of(EnchantmentUpgradeItems.REFINED_AZURE_INGOT), false);
        add("minecraft", "feather_falling", 4, EnchantmentUpgradeRarity.UNCOMMON, EquipmentFamily.BOOTS, Ingredient.of(MagnetismItems.AZURE_CRYSTAL), false);
        add("minecraft", "fire_aspect", 2, EnchantmentUpgradeRarity.RARE, EquipmentFamily.SWORD, Ingredient.of(Items.BLAZE_POWDER), false);
        add("minecraft", "fire_protection", 4, EnchantmentUpgradeRarity.UNCOMMON, EquipmentFamily.ARMOR, Ingredient.of(MagnetismItems.AZURE_CRYSTAL), false);
        add("minecraft", "flame", 1, EnchantmentUpgradeRarity.EPIC, EquipmentFamily.BOW, Ingredient.of(Items.BLAZE_POWDER), false);
        add("minecraft", "fortune", 3, EnchantmentUpgradeRarity.RARE, EquipmentFamily.TOOLS, Ingredient.of(EnchantmentUpgradeItems.REFINED_AZURE_INGOT), false);
        add("minecraft", "frost_walker", 2, EnchantmentUpgradeRarity.RARE, EquipmentFamily.BOOTS, Ingredient.of(Items.PRISMARINE_CRYSTALS), false);
        add("minecraft", "impaling", 5, EnchantmentUpgradeRarity.UNCOMMON, EquipmentFamily.TRIDENT, Ingredient.of(Items.PRISMARINE_CRYSTALS), false);
        add("minecraft", "infinity", 1, EnchantmentUpgradeRarity.EPIC, EquipmentFamily.BOW, Ingredient.of(Items.ENDER_PEARL), false);
        add("minecraft", "knockback", 2, EnchantmentUpgradeRarity.UNCOMMON, EquipmentFamily.SWORD, Ingredient.of(MagnetismItems.CRIMSON_CRYSTAL), false);
        add("minecraft", "looting", 3, EnchantmentUpgradeRarity.RARE, EquipmentFamily.SWORD, Ingredient.of(MagnetismItems.CRIMSON_CRYSTAL), false);
        add("minecraft", "loyalty", 3, EnchantmentUpgradeRarity.UNCOMMON, EquipmentFamily.TRIDENT, Ingredient.of(Items.PRISMARINE_CRYSTALS), false);
        add("minecraft", "luck_of_the_sea", 3, EnchantmentUpgradeRarity.RARE, EquipmentFamily.FISHING_ROD, Ingredient.of(EnchantmentUpgradeItems.REFINED_AZURE_INGOT), false);
        add("minecraft", "lunge", 3, EnchantmentUpgradeRarity.RARE, EquipmentFamily.SPEAR, Ingredient.of(Items.BREEZE_ROD), false);
        add("minecraft", "lure", 3, EnchantmentUpgradeRarity.RARE, EquipmentFamily.FISHING_ROD, Ingredient.of(Items.PRISMARINE_CRYSTALS), false);
        add("minecraft", "mending", 1, EnchantmentUpgradeRarity.EPIC, EquipmentFamily.ALL_DAMAGEABLE, Ingredient.of(EnchantmentUpgradeItems.REFINED_AZURE_INGOT), true);
        add("minecraft", "multishot", 1, EnchantmentUpgradeRarity.EPIC, EquipmentFamily.CROSSBOW, Ingredient.of(MagnetismItems.CRIMSON_CRYSTAL), false);
        add("minecraft", "piercing", 4, EnchantmentUpgradeRarity.RARE, EquipmentFamily.CROSSBOW, Ingredient.of(MagnetismItems.CRIMSON_CRYSTAL), false);
        add("minecraft", "power", 5, EnchantmentUpgradeRarity.COMMON, EquipmentFamily.BOW, Ingredient.of(MagnetismItems.CRIMSON_CRYSTAL), false);
        add("minecraft", "projectile_protection", 4, EnchantmentUpgradeRarity.UNCOMMON, EquipmentFamily.ARMOR, Ingredient.of(MagnetismItems.AZURE_CRYSTAL), false);
        add("minecraft", "protection", 4, EnchantmentUpgradeRarity.COMMON, EquipmentFamily.ARMOR, Ingredient.of(MagnetismItems.AZURE_CRYSTAL), false);
        add("minecraft", "punch", 2, EnchantmentUpgradeRarity.RARE, EquipmentFamily.BOW, Ingredient.of(MagnetismItems.CRIMSON_CRYSTAL), false);
        add("minecraft", "quick_charge", 3, EnchantmentUpgradeRarity.RARE, EquipmentFamily.CROSSBOW, Ingredient.of(MagnetismItems.CRIMSON_CRYSTAL), false);
        add("minecraft", "respiration", 3, EnchantmentUpgradeRarity.UNCOMMON, EquipmentFamily.HELMET, Ingredient.of(Items.PRISMARINE_CRYSTALS), false);
        add("minecraft", "riptide", 3, EnchantmentUpgradeRarity.EPIC, EquipmentFamily.TRIDENT, Ingredient.of(Items.PRISMARINE_CRYSTALS), false);
        add("minecraft", "sharpness", 5, EnchantmentUpgradeRarity.COMMON, EquipmentFamily.SWORD_OR_AXE, Ingredient.of(MagnetismItems.CRIMSON_CRYSTAL), false);
        add("minecraft", "silk_touch", 1, EnchantmentUpgradeRarity.EPIC, EquipmentFamily.TOOLS, Ingredient.of(EnchantmentUpgradeItems.REFINED_AZURE_INGOT), false);
        add("minecraft", "smite", 5, EnchantmentUpgradeRarity.UNCOMMON, EquipmentFamily.SWORD_OR_AXE, Ingredient.of(MagnetismItems.CRIMSON_CRYSTAL), false);
        add("minecraft", "soul_speed", 3, EnchantmentUpgradeRarity.EPIC, EquipmentFamily.BOOTS, Ingredient.of(Items.ECHO_SHARD), false);
        add("minecraft", "sweeping_edge", 3, EnchantmentUpgradeRarity.RARE, EquipmentFamily.SWORD, Ingredient.of(MagnetismItems.CRIMSON_CRYSTAL), false);
        add("minecraft", "swift_sneak", 3, EnchantmentUpgradeRarity.EPIC, EquipmentFamily.LEGGINGS, Ingredient.of(Items.ECHO_SHARD), false);
        add("minecraft", "thorns", 3, EnchantmentUpgradeRarity.RARE, EquipmentFamily.ARMOR, Ingredient.of(MagnetismItems.AZURE_CRYSTAL), false);
        add("minecraft", "unbreaking", 3, EnchantmentUpgradeRarity.COMMON, EquipmentFamily.ALL_DAMAGEABLE, Ingredient.of(EnchantmentUpgradeItems.REFINED_AZURE_INGOT), false);
        add("minecraft", "wind_burst", 3, EnchantmentUpgradeRarity.LEGENDARY, EquipmentFamily.MACE, Ingredient.of(Items.BREEZE_ROD), false);

        // ArcaneVault catalogue. Quest-only enchants remain visible but cannot enter the recipe registry.
        add(ArcaneVault.MOD_ID, "bastion", 5, EnchantmentUpgradeRarity.LEGENDARY, EquipmentFamily.ARMOR, Ingredient.of(MagnetismItems.AZURE_CRYSTAL), false);
        add(ArcaneVault.MOD_ID, "echolocator", 3, EnchantmentUpgradeRarity.RARE, EquipmentFamily.HELMET, Ingredient.of(Items.ECHO_SHARD), false);
        add(ArcaneVault.MOD_ID, "glowcap", 3, EnchantmentUpgradeRarity.UNCOMMON, EquipmentFamily.HELMET, Ingredient.of(Items.GLOW_INK_SAC), false);
        add(ArcaneVault.MOD_ID, "strike", 1, EnchantmentUpgradeRarity.LEGENDARY, EquipmentFamily.SWORD, Ingredient.of(EnchantmentUpgradeItems.CRIMSON_INGOT), false);
        add(ArcaneVault.MOD_ID, "iaido", 3, EnchantmentUpgradeRarity.EPIC, EquipmentFamily.SWORD, Ingredient.of(Items.BREEZE_ROD), false);
        add(ArcaneVault.MOD_ID, "swirl", 1, EnchantmentUpgradeRarity.LEGENDARY, EquipmentFamily.SWORD, Ingredient.of(EnchantmentUpgradeItems.CRIMSON_INGOT), false);
        add(ArcaneVault.MOD_ID, "samsara", 1, EnchantmentUpgradeRarity.UNIQUE, EquipmentFamily.ARMOR, Ingredient.of(MagnetismItems.AZURE_CRYSTAL), false);
        add(ArcaneVault.MOD_ID, "broadwork", 1, EnchantmentUpgradeRarity.EPIC, EquipmentFamily.ARMOR, Ingredient.of(MagnetismItems.AZURE_CRYSTAL), false);
        add(ArcaneVault.MOD_ID, "magnetism", 1, EnchantmentUpgradeRarity.EPIC, EquipmentFamily.ARMOR, Ingredient.of(MagnetismItems.AZURE_CRYSTAL), false);
        add(ArcaneVault.MOD_ID, "oathvolley", 3, EnchantmentUpgradeRarity.LEGENDARY, EquipmentFamily.CROSSBOW, Ingredient.of(EnchantmentUpgradeItems.CRIMSON_INGOT), true);
        add(ArcaneVault.MOD_ID, "quarry", 3, EnchantmentUpgradeRarity.RARE, EquipmentFamily.TOOLS, Ingredient.of(EnchantmentUpgradeItems.REFINED_AZURE_INGOT), false);
        add(ArcaneVault.MOD_ID, "preservation", 5, EnchantmentUpgradeRarity.RARE, EquipmentFamily.SHIELD, Ingredient.of(MagnetismItems.AZURE_CRYSTAL), false);
        add(ArcaneVault.MOD_ID, "thermal_glide", 3, EnchantmentUpgradeRarity.RARE, EquipmentFamily.ELYTRA, Ingredient.of(Items.BLAZE_POWDER), false);
        add(ArcaneVault.MOD_ID, "tailwind", 3, EnchantmentUpgradeRarity.EPIC, EquipmentFamily.ELYTRA, Ingredient.of(Items.BREEZE_ROD), false);
        add(ArcaneVault.MOD_ID, "leyline", 512, EnchantmentUpgradeRarity.UNIQUE, EquipmentFamily.ALL_DAMAGEABLE, Ingredient.of(EnchantmentUpgradeItems.REFINED_AZURE_INGOT), false);
    }

    private static void add(String namespace, String path, int maxLevel, EnchantmentUpgradeRarity rarity,
                            EquipmentFamily family, Ingredient material, boolean locked) {
        ResourceKey<Enchantment> key = ResourceKey.create(Registries.ENCHANTMENT,
                Identifier.fromNamespaceAndPath(namespace, path));
        Definition definition = new Definition(key, maxLevel, rarity, family, locked, material.toString());
        DEFINITIONS.put(key, definition);
        if (locked || !rarity.isUpgradeable() || maxLevel <= 1) return;

        Ingredient equipment = family.ingredient();
        Item tile = EnchantmentUpgradeItems.tile(rarity);
        if (tile == null) return;
        Ingredient tileIngredient = Ingredient.of(tile);
        for (int from = 1; from < maxLevel; from++) {
            int target = from + 1;
            int index = costIndex(rarity, target);
            int tileCount = ceilDiv(index, 4);
            int equipmentCount = ceilDiv(index, 8);
            int materialCount = ceilDiv(index, 3);
            int playerXp = safePlayerXp(index);
            int leylineXp = safeMultiply(index, 12);
            EnchantmentUpgradeService.registerRecipe(new EnchantmentUpgradeService.UpgradeRecipe(
                    key, from, target, equipment, tileIngredient, tileCount, equipmentCount,
                    material, materialCount, playerXp, leylineXp, rarity));
        }
    }

    private static int costIndex(EnchantmentUpgradeRarity rarity, int targetLevel) {
        long value = (long) rarity.baseIndex() * levelMultiplier(targetLevel);
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, value));
    }

    private static int levelMultiplier(int targetLevel) {
        int[] early = {0, 0, 1, 2, 3, 5, 8, 12};
        if (targetLevel < early.length) return early[targetLevel];
        long extra = targetLevel - 7L;
        long value = 12L + 3L * extra + extra * extra;
        return (int) Math.min(Integer.MAX_VALUE, value);
    }

    private static int ceilDiv(int value, int divisor) {
        return (int) Math.max(1L, Math.min(64L, ((long) value + divisor - 1L) / divisor));
    }

    private static int safePlayerXp(int value) {
        long cost = ((long) value * 3L + 1L) / 2L;
        return (int) Math.max(1L, Math.min(Integer.MAX_VALUE, cost));
    }

    private static int safeMultiply(int value, int multiplier) {
        return (int) Math.min(Integer.MAX_VALUE, (long) value * multiplier);
    }

    public static Definition get(ResourceKey<Enchantment> key) { return DEFINITIONS.get(key); }
    public static List<Definition> definitions() { return List.copyOf(DEFINITIONS.values()); }
}
