package com.usuup.arcanevault;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Server-authoritative, data-driven one-enchantment-level transaction. */
public final class EnchantmentUpgradeService {
    public enum XpSource { PLAYER, LEYLINE }

    public record UpgradeRecipe(ResourceKey<Enchantment> enchantment, int fromLevel, int toLevel,
                                Ingredient equipmentFamily, Ingredient upgradeItem, int upgradeItemCount,
                                int equipmentMaterialCount, Ingredient enchantmentMaterial,
                                int enchantmentMaterialCount, int playerExperienceLevelCost,
                                int leylineExperienceCost, EnchantmentUpgradeRarity rarity) {
        public UpgradeRecipe {
            if (enchantment == null || fromLevel < 1 || toLevel != fromLevel + 1
                    || equipmentFamily == null || upgradeItem == null || enchantmentMaterial == null
                    || upgradeItemCount < 1 || equipmentMaterialCount < 1 || enchantmentMaterialCount < 1
                    || playerExperienceLevelCost < 1 || leylineExperienceCost < 1
                    || rarity == null || !rarity.isUpgradeable()) {
                throw new IllegalArgumentException("Invalid Enchantment Upgrade recipe.");
            }
        }
    }

    private record RecipeKey(ResourceKey<Enchantment> enchantment, int fromLevel) { }
    private record UpgradeContext(UpgradeRecipe recipe, ItemStack target) { }

    private static final Map<RecipeKey, List<UpgradeRecipe>> RECIPES = new HashMap<>();

    private EnchantmentUpgradeService() { }

    public static void registerRecipe(UpgradeRecipe recipe) {
        if (recipe == null) throw new IllegalArgumentException("Recipe cannot be null.");
        List<UpgradeRecipe> recipes = RECIPES.computeIfAbsent(
                new RecipeKey(recipe.enchantment(), recipe.fromLevel()), ignored -> new ArrayList<>());
        if (recipes.stream().anyMatch(existing -> existing.rarity() == recipe.rarity()
                && existing.equipmentFamily().equals(recipe.equipmentFamily()))) {
            throw new IllegalStateException("Duplicate Enchantment Upgrade recipe for " + recipe.enchantment()
                    + " from level " + recipe.fromLevel());
        }
        recipes.add(recipe);
    }

    public static List<UpgradeRecipe> getRecipes(ResourceKey<Enchantment> enchantment, int fromLevel) {
        return List.copyOf(RECIPES.getOrDefault(new RecipeKey(enchantment, fromLevel), List.of()));
    }

    public static Optional<UpgradeRecipe> getRecipe(ResourceKey<Enchantment> enchantment, int fromLevel,
                                                      ItemStack targetEquipment) {
        if (targetEquipment == null || targetEquipment.isEmpty()) return Optional.empty();
        return getRecipes(enchantment, fromLevel).stream()
                .filter(recipe -> recipe.equipmentFamily().test(targetEquipment))
                .findFirst();
    }

    public static boolean canUpgrade(ServerPlayer player, Container input,
                                     ResourceKey<Enchantment> selectedEnchantment, XpSource xpSource) {
        return validate(player, input, selectedEnchantment, xpSource) != null;
    }

    public static boolean tryUpgrade(ServerPlayer player, Container input,
                                     ResourceKey<Enchantment> selectedEnchantment) {
        return tryUpgrade(player, input, selectedEnchantment, XpSource.PLAYER);
    }

    public static boolean tryUpgrade(ServerPlayer player, Container input,
                                     ResourceKey<Enchantment> selectedEnchantment, XpSource xpSource) {
        UpgradeContext context = validate(player, input, selectedEnchantment, xpSource);
        if (context == null) return false;

        UpgradeRecipe recipe = context.recipe();
        ItemStack upgraded = context.target().copy();
        Holder<Enchantment> enchantment = player.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(recipe.enchantment());
        ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(
                upgraded.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        mutable.set(enchantment, recipe.toLevel());
        upgraded.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());

        // Debit the selected XP source only after every item and level check has passed.
        if (!player.getAbilities().instabuild) {
            if (xpSource == XpSource.PLAYER) {
                player.giveExperienceLevels(-recipe.playerExperienceLevelCost());
            } else if (!LeylineSavedData.get(player.level().getServer())
                    .spend(player.getUUID(), recipe.leylineExperienceCost())) {
                return false;
            }
        }

        input.setItem(0, upgraded);
        shrink(input, 1, recipe.upgradeItemCount());
        shrink(input, 2, recipe.equipmentMaterialCount());
        shrink(input, 3, recipe.enchantmentMaterialCount());
        input.setChanged();
        return true;
    }

    private static UpgradeContext validate(ServerPlayer player, Container input,
                                            ResourceKey<Enchantment> selectedEnchantment, XpSource xpSource) {
        if (player == null || player.isRemoved() || player.isSpectator() || player.level().getServer() == null
                || input == null || selectedEnchantment == null || xpSource == null
                || input.getContainerSize() < 4) return null;

        ItemStack target = input.getItem(0);
        ItemStack tile = input.getItem(1);
        ItemStack equipmentMaterial = input.getItem(2);
        ItemStack enchantmentMaterial = input.getItem(3);
        if (target.isEmpty() || target.getCount() != 1 || tile.isEmpty()
                || equipmentMaterial.isEmpty() || enchantmentMaterial.isEmpty()
                || target == tile || target == equipmentMaterial || target == enchantmentMaterial
                || tile == equipmentMaterial || tile == enchantmentMaterial || equipmentMaterial == enchantmentMaterial) {
            return null;
        }

        int currentLevel = ArcaneVaultEnchantmentLevels.getLevel(target, selectedEnchantment);
        UpgradeRecipe recipe = getRecipe(selectedEnchantment, currentLevel, target).orElse(null);
        if (recipe == null || recipe.toLevel() != currentLevel + 1
                || tile.getCount() < recipe.upgradeItemCount()
                || !recipe.upgradeItem().test(tile)
                || equipmentMaterial.getCount() < recipe.equipmentMaterialCount()
                || enchantmentMaterial.getCount() < recipe.enchantmentMaterialCount()
                || !recipe.enchantmentMaterial().test(enchantmentMaterial)) return null;

        Optional<Ingredient> requiredEquipmentMaterial = resolveEquipmentMaterial(target);
        if (requiredEquipmentMaterial.isEmpty() || !requiredEquipmentMaterial.get().test(equipmentMaterial)) return null;

        Holder<Enchantment> holder = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(recipe.enchantment());
        if (recipe.toLevel() > holder.value().getMaxLevel()) return null;

        if (recipe.enchantment().equals(LeylineEnchantment.KEY)
                && recipe.toLevel() > LeylineEnchantment.getMaximumUpgradeLevel(player, target)) return null;

        if (!player.getAbilities().instabuild) {
            if (xpSource == XpSource.PLAYER && player.experienceLevel < recipe.playerExperienceLevelCost()) return null;
            if (xpSource == XpSource.LEYLINE) {
                if (LeylineEnchantment.countEligibleStacks(player) <= 0
                        && !recipe.enchantment().equals(LeylineEnchantment.KEY)) return null;
                if (LeylineSavedData.get(player.level().getServer()).getBalance(player.getUUID()).bank()
                        < recipe.leylineExperienceCost()) return null;
            }
        }
        return new UpgradeContext(recipe, target);
    }

    private static void shrink(Container input, int slot, int amount) {
        ItemStack stack = input.getItem(slot);
        stack.shrink(amount);
        if (stack.isEmpty()) input.setItem(slot, ItemStack.EMPTY);
    }

    /** Exact equipment-to-material mapping approved by the project owner. */
    public static Optional<Ingredient> resolveEquipmentMaterial(ItemStack equipment) {
        if (equipment == null || equipment.isEmpty()) return Optional.empty();
        String path = BuiltInRegistries.ITEM.getKey(equipment.getItem()).getPath();

        if (path.startsWith("wooden_")) {
            Item[] planks = BuiltInRegistries.ITEM.stream()
                    .filter(item -> BuiltInRegistries.ITEM.getKey(item).getPath().endsWith("_planks"))
                    .toArray(Item[]::new);
            return planks.length == 0 ? Optional.empty() : Optional.of(Ingredient.of(planks));
        }
        if (path.startsWith("iron_")) return Optional.of(Ingredient.of(Items.IRON_INGOT));
        if (path.startsWith("chainmail_")) return Optional.of(Ingredient.of(Items.IRON_INGOT));
        if (path.startsWith("copper_")) return Optional.of(Ingredient.of(Items.COPPER_INGOT));
        if (path.startsWith("golden_")) return Optional.of(Ingredient.of(Items.GOLD_INGOT));
        if (path.startsWith("diamond_")) return Optional.of(Ingredient.of(Items.DIAMOND));
        if (path.startsWith("netherite_")) return Optional.of(Ingredient.of(Items.DIAMOND));
        if (path.startsWith("leather_")) return Optional.of(Ingredient.of(Items.LEATHER));
        if (path.equals("turtle_helmet")) return Optional.of(Ingredient.of(Items.TURTLE_SCUTE));
        if (path.equals("bow") || path.equals("crossbow")) return Optional.of(Ingredient.of(Items.IRON_INGOT));
        if (path.equals("mace")) return Optional.of(Ingredient.of(Items.BREEZE_ROD));
        if (path.equals("trident")) return Optional.of(Ingredient.of(Items.TRIDENT));
        return Optional.empty();
    }

    public static void register() { }
}
