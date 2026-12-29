package com.usuup.arcanevault;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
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
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.List;
import java.util.Optional;

/**
 * Server-authoritative core for the Enchantment Upgrade prototype.
 * Recipe registration is intentionally empty until the final material/cost catalogue is approved.
 *
 * Input container layout: 0 target equipment, 1 generic Upgrade Item,
 * 2 equipment base material, 3 enchantment-related material.
 */
public final class EnchantmentUpgradeService {
    public record UpgradeRecipe(ResourceKey<Enchantment> enchantment, int fromLevel, int toLevel,
                                Ingredient equipmentFamily, Ingredient upgradeItem,
                                Ingredient enchantmentMaterial, int experienceLevelCost) {
        public UpgradeRecipe {
            if (enchantment == null || fromLevel < 1 || toLevel != fromLevel + 1
                    || equipmentFamily == null || upgradeItem == null || enchantmentMaterial == null || experienceLevelCost < 1)
                throw new IllegalArgumentException("Invalid Enchantment Upgrade recipe.");
        }
    }

    private record RecipeKey(ResourceKey<Enchantment> enchantment, int fromLevel) { }
    private record UpgradeContext(UpgradeRecipe recipe, ItemStack target) { }

    private static final Map<RecipeKey, List<UpgradeRecipe>> RECIPES = new HashMap<>();
    private static final Map<Item, Ingredient> EQUIPMENT_MATERIAL_OVERRIDES = new IdentityHashMap<>();

    static {
        // Explicit substitutes for equipment without a conventional material tier.
        EQUIPMENT_MATERIAL_OVERRIDES.put(Items.SHEARS, Ingredient.of(Items.IRON_INGOT));
        EQUIPMENT_MATERIAL_OVERRIDES.put(Items.FISHING_ROD, Ingredient.of(Items.STRING));
    }

    private EnchantmentUpgradeService() { }

    public static void registerRecipe(UpgradeRecipe recipe) {
        if (recipe == null) throw new IllegalArgumentException("Recipe cannot be null.");
        RECIPES.computeIfAbsent(new RecipeKey(recipe.enchantment(), recipe.fromLevel()), ignored -> new ArrayList<>())
                .add(recipe);
    }

    /** Recipes are registered per enchantment level and equipment family; the UI can read this list for previews. */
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

    public static void registerEquipmentMaterial(Item equipment, Ingredient material) {
        if (equipment == null || material == null) throw new IllegalArgumentException("Equipment material mapping cannot be null.");
        EQUIPMENT_MATERIAL_OVERRIDES.put(equipment, material);
    }

    /** Returns an empty Optional for unknown equipment; unknown items must never become free. */
    public static Optional<Ingredient> resolveEquipmentMaterial(ItemStack equipment) {
        if (equipment == null || equipment.isEmpty()) return Optional.empty();
        Ingredient override = EQUIPMENT_MATERIAL_OVERRIDES.get(equipment.getItem());
        if (override != null) return Optional.of(override);
        String path = BuiltInRegistries.ITEM.getKey(equipment.getItem()).getPath();
        if (path.startsWith("leather_")) return Optional.of(Ingredient.of(Items.LEATHER));
        if (path.startsWith("chainmail_") || path.startsWith("iron_")) return Optional.of(Ingredient.of(Items.IRON_INGOT));
        if (path.startsWith("golden_")) return Optional.of(Ingredient.of(Items.GOLD_INGOT));
        if (path.startsWith("diamond_")) return Optional.of(Ingredient.of(Items.DIAMOND));
        if (path.startsWith("netherite_")) return Optional.of(Ingredient.of(Items.NETHERITE_INGOT));
        if (path.startsWith("wooden_")) return Optional.of(Ingredient.of(Items.OAK_PLANKS, Items.SPRUCE_PLANKS,
                Items.BIRCH_PLANKS, Items.JUNGLE_PLANKS, Items.ACACIA_PLANKS, Items.DARK_OAK_PLANKS,
                Items.MANGROVE_PLANKS, Items.CHERRY_PLANKS, Items.BAMBOO_PLANKS,
                Items.CRIMSON_PLANKS, Items.WARPED_PLANKS));
        if (path.startsWith("stone_")) return Optional.of(Ingredient.of(Items.COBBLESTONE));
        if (path.equals("turtle_helmet")) return Optional.of(Ingredient.of(Items.TURTLE_SCUTE));
        if (path.equals("bow") || path.equals("crossbow")) return Optional.of(Ingredient.of(Items.STRING));
        return Optional.empty();
    }

    public static boolean canUpgrade(ServerPlayer player, Container input, ResourceKey<Enchantment> selectedEnchantment) {
        return validate(player, input, selectedEnchantment) != null;
    }

    /**
     * Validates every slot and XP cost before changing anything. Exactly one enchantment
     * level is upgraded; all unrelated item components and enchantments are preserved.
     */
    public static boolean tryUpgrade(ServerPlayer player, Container input, ResourceKey<Enchantment> selectedEnchantment) {
        UpgradeContext context = validate(player, input, selectedEnchantment);
        if (context == null) return false;
        UpgradeRecipe recipe = context.recipe();
        ItemStack upgraded = context.target().copy();
        Holder<Enchantment> enchantment = player.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(recipe.enchantment());
        ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(
                upgraded.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        mutable.set(enchantment, recipe.toLevel());
        upgraded.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());

        // Commit only after the result stack is fully prepared.
        input.setItem(0, upgraded);
        for (int slot = 1; slot <= 3; slot++) {
            ItemStack ingredient = input.getItem(slot);
            ingredient.shrink(1);
            if (ingredient.isEmpty()) input.setItem(slot, ItemStack.EMPTY);
        }
        if (!player.getAbilities().instabuild) player.giveExperienceLevels(-recipe.experienceLevelCost());
        input.setChanged();
        return true;
    }

    private static UpgradeContext validate(ServerPlayer player, Container input,
                                            ResourceKey<Enchantment> selectedEnchantment) {
        if (player == null || player.isRemoved() || player.isSpectator() || input == null
                || selectedEnchantment == null || input.getContainerSize() < 4) return null;
        ItemStack target = input.getItem(0);
        ItemStack upgradeItem = input.getItem(1);
        ItemStack equipmentMaterial = input.getItem(2);
        ItemStack enchantmentMaterial = input.getItem(3);
        if (target.isEmpty() || target.getCount() != 1 || upgradeItem.isEmpty()
                || equipmentMaterial.isEmpty() || enchantmentMaterial.isEmpty()) return null;

        int currentLevel = ArcaneVaultEnchantmentLevels.getLevel(target, selectedEnchantment);
        UpgradeRecipe recipe = getRecipe(selectedEnchantment, currentLevel, target).orElse(null);
        if (recipe == null || recipe.toLevel() != currentLevel + 1) return null;
        Optional<Ingredient> requiredEquipmentMaterial = resolveEquipmentMaterial(target);
        if (requiredEquipmentMaterial.isEmpty()
                || !recipe.upgradeItem().test(upgradeItem)
                || !requiredEquipmentMaterial.get().test(equipmentMaterial)
                || !recipe.enchantmentMaterial().test(enchantmentMaterial)) return null;
        if (!player.getAbilities().instabuild && player.experienceLevel < recipe.experienceLevelCost()) return null;
        return new UpgradeContext(recipe, target);
    }
}