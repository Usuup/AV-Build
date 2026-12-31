package com.usuup.arcanevault;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public final class ArmorEnchantmentGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void magnetismRequiresWornArmorEnchantmentNotLegacyMagnetItem(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(!MagnetismService.isActive(player),
                "Magnetism is inactive when no armor carries its enchantment.");

        player.getInventory().setItem(0, new ItemStack(MagnetismItems.MAGNET));
        helper.assertTrue(!MagnetismService.isActive(player),
                "The legacy Magnet inventory item no longer activates Magnetism.");

        Holder<Enchantment> magnetism = player.level().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(CombatEnchantmentKeys.MAGNETISM);
        ItemStack chestplate = new ItemStack(Items.IRON_CHESTPLATE);
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(
                chestplate.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        enchantments.set(magnetism, 1);
        chestplate.set(DataComponents.ENCHANTMENTS, enchantments.toImmutable());
        player.setItemSlot(EquipmentSlot.CHEST, chestplate);

        helper.assertTrue(MagnetismService.isActive(player) && MagnetismService.isUnlocked(player),
                "Wearing Magnetism on armor activates the passive effect without Talent unlock.");
        helper.assertTrue(MagnetismService.unlock(player),
                "The legacy unlock entry point only reports the equipped passive state.");

        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        helper.assertTrue(!MagnetismService.isActive(player),
                "Removing the enchanted armor immediately deactivates Magnetism.");
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(String methodName, GameTestHelper helper) throws ReflectiveOperationException {
        var method = getClass().getDeclaredMethod(methodName, GameTestHelper.class);
        method.invoke(this, helper);
    }
}
