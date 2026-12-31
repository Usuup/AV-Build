package com.usuup.arcanevault;

import java.lang.reflect.Method;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public final class EnchantmentUpgradeGameTests implements CustomTestMethodInvoker {
    private static ResourceKey<Enchantment> key(String path) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("minecraft", path));
    }

    private static ItemStack enchanted(ServerPlayer player, ItemStack stack, ResourceKey<Enchantment> key, int level) {
        Holder<Enchantment> holder = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(
                stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        mutable.set(holder, level);
        stack.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());
        return stack;
    }

    private static SimpleContainer sharpnessInputs(ServerPlayer player) {
        SimpleContainer input = new SimpleContainer(4);
        ItemStack target = enchanted(player, new ItemStack(Items.DIAMOND_SWORD), key("sharpness"), 1);
        input.setItem(0, target);
        EnchantmentUpgradeService.UpgradeRecipe recipe = EnchantmentUpgradeService
                .getRecipe(key("sharpness"), 1, target).orElseThrow();
        input.setItem(1, new ItemStack(EnchantmentUpgradeItems.COMMON_TILE, recipe.upgradeItemCount()));
        input.setItem(2, new ItemStack(Items.DIAMOND, recipe.equipmentMaterialCount()));
        input.setItem(3, new ItemStack(MagnetismItems.CRIMSON_CRYSTAL, recipe.enchantmentMaterialCount()));
        return input;
    }

    @GameTest
    public void upgradeUsesReusableRecipeAndPreservesUnselectedEnchantments(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getAbilities().instabuild = false;
        player.giveExperienceLevels(20);
        SimpleContainer input = sharpnessInputs(player);
        ItemStack target = input.getItem(0);
        Holder<Enchantment> looting = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(key("looting"));
        ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(
                target.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        mutable.set(looting, 1);
        target.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());

        EnchantmentUpgradeService.UpgradeRecipe recipe = EnchantmentUpgradeService
                .getRecipe(key("sharpness"), 1, target).orElseThrow();
        int startingLevels = player.experienceLevel;
        helper.assertTrue(EnchantmentUpgradeService.tryUpgrade(player, input, key("sharpness"),
                        EnchantmentUpgradeService.XpSource.PLAYER),
                "The registered Sharpness I → II recipe must succeed with all four inputs and enough Player XP.");

        ItemStack upgraded = input.getItem(0);
        helper.assertTrue(ArcaneVaultEnchantmentLevels.getLevel(upgraded, key("sharpness")) == 2,
                "Only the selected Sharpness enchantment must advance by one level.");
        helper.assertTrue(ArcaneVaultEnchantmentLevels.getLevel(upgraded, key("looting")) == 1,
                "The unrelated Looting enchantment must remain unchanged.");
        helper.assertTrue(player.experienceLevel == startingLevels - recipe.playerExperienceLevelCost(),
                "The transaction must deduct exactly the configured Player XP levels.");
        helper.assertTrue(input.getItem(1).isEmpty() && input.getItem(2).isEmpty() && input.getItem(3).isEmpty(),
                "The transaction must consume the exact required tile and material quantities.");
        helper.succeed();
    }

    @GameTest
    public void insufficientLeylineXpRejectsWithoutConsumingInputs(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getAbilities().instabuild = false;
        ItemStack carrier = enchanted(player, new ItemStack(Items.DIAMOND_PICKAXE), LeylineEnchantment.KEY, 1);
        player.getInventory().setItem(0, carrier);
        LeylineSavedData bank = LeylineSavedData.get(player.level().getServer());
        bank.recordExperience(player.getUUID(), 165, 2_000);
        SimpleContainer input = sharpnessInputs(player);
        EnchantmentUpgradeService.UpgradeRecipe recipe = EnchantmentUpgradeService
                .getRecipe(key("sharpness"), 1, input.getItem(0)).orElseThrow();
        int bankBefore = bank.getBalance(player.getUUID()).bank();
        int tileBefore = input.getItem(1).getCount();
        int equipmentBefore = input.getItem(2).getCount();
        int materialBefore = input.getItem(3).getCount();

        helper.assertTrue(bankBefore < recipe.leylineExperienceCost(),
                "The test setup must have less Leyline XP than the recipe requires.");
        helper.assertTrue(!EnchantmentUpgradeService.tryUpgrade(player, input, key("sharpness"),
                        EnchantmentUpgradeService.XpSource.LEYLINE),
                "An insufficient selected Leyline XP source must reject the transaction.");

        helper.assertTrue(ArcaneVaultEnchantmentLevels.getLevel(input.getItem(0), key("sharpness")) == 1,
                "A rejected transaction must not change the target enchantment.");
        helper.assertTrue(input.getItem(1).getCount() == tileBefore
                        && input.getItem(2).getCount() == equipmentBefore
                        && input.getItem(3).getCount() == materialBefore,
                "A rejected transaction must not consume any input materials.");
        helper.assertTrue(bank.getBalance(player.getUUID()).bank() == bankBefore,
                "A rejected transaction must not debit the Leyline XP bank.");
        helper.succeed();
    }

    @GameTest
    public void leylineUpgradeCeilingReusesExistingItemCountMultiplier(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack target = enchanted(player, new ItemStack(Items.DIAMOND_PICKAXE), LeylineEnchantment.KEY, 1);

        helper.assertTrue(LeylineEnchantment.getMaximumUpgradeLevel(player, target) == 32,
                "One Leyline item (the target input) must retain the base Level 32 multiplier.");
        for (int slot = 0; slot < 4; slot++) {
            player.getInventory().setItem(slot, enchanted(player, new ItemStack(Items.DIAMOND_AXE),
                    LeylineEnchantment.KEY, 1));
        }
        helper.assertTrue(LeylineEnchantment.getMaximumUpgradeLevel(player, target) == 512,
                "Five counted Leyline items must reuse the existing ×16 bank-capacity multiplier.");
        helper.succeed();
    }

    @GameTest
    public void equipmentMaterialResolverMatchesApprovedMappings(GameTestHelper helper) {
        helper.assertTrue(EnchantmentUpgradeService.resolveEquipmentMaterial(new ItemStack(Items.WOODEN_SWORD))
                        .orElseThrow().test(new ItemStack(Items.OAK_PLANKS)),
                "Wooden equipment must require Planks.");
        helper.assertTrue(EnchantmentUpgradeService.resolveEquipmentMaterial(new ItemStack(Items.NETHERITE_SWORD))
                        .orElseThrow().test(new ItemStack(Items.DIAMOND)),
                "Netherite equipment must require Diamond, not Netherite Ingot.");
        helper.assertTrue(EnchantmentUpgradeService.resolveEquipmentMaterial(new ItemStack(Items.CHAINMAIL_HELMET))
                        .orElseThrow().test(new ItemStack(Items.IRON_INGOT)),
                "Chainmail equipment must require Iron Ingot.");
        helper.assertTrue(EnchantmentUpgradeService.resolveEquipmentMaterial(new ItemStack(Items.BOW))
                        .orElseThrow().test(new ItemStack(Items.IRON_INGOT)),
                "Bow must require Iron Ingot.");
        helper.assertTrue(EnchantmentUpgradeService.resolveEquipmentMaterial(new ItemStack(Items.MACE))
                        .orElseThrow().test(new ItemStack(Items.BREEZE_ROD)),
                "Mace must require Breeze Rod.");
        helper.assertTrue(EnchantmentUpgradeService.resolveEquipmentMaterial(new ItemStack(Items.TRIDENT))
                        .orElseThrow().test(new ItemStack(Items.TRIDENT)),
                "Trident must require a Trident.");
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
