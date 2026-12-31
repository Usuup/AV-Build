package com.usuup.arcanevault;

import java.lang.reflect.Method;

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
import net.minecraft.world.item.enchantment.Enchantments;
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

        @GameTest
    public void bastionUsesHighestLevelAcrossAllArmorSlots(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Holder<Enchantment> protection = player.level().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION);
        Holder<Enchantment> bastion = player.level().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(CombatEnchantmentKeys.BASTION);

        ItemStack helmet = new ItemStack(Items.IRON_HELMET);
        ItemEnchantments.Mutable helmetEnchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        helmetEnchantments.set(protection, 4);
        helmetEnchantments.set(bastion, 4);
        helmet.set(DataComponents.ENCHANTMENTS, helmetEnchantments.toImmutable());
        player.setItemSlot(EquipmentSlot.HEAD, helmet);

        ItemStack chestplate = new ItemStack(Items.IRON_CHESTPLATE);
        ItemEnchantments.Mutable chestEnchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        chestEnchantments.set(protection, 2);
        chestEnchantments.set(bastion, 2);
        chestplate.set(DataComponents.ENCHANTMENTS, chestEnchantments.toImmutable());
        player.setItemSlot(EquipmentSlot.CHEST, chestplate);

        helper.assertTrue(BastionEnchantment.getHighestArmorLevel(player) == 4,
                "Bastion uses its highest level across all worn armor.");
        helper.assertTrue(ArcaneVaultEnchantmentLevels.getLevel(helmet, Enchantments.PROTECTION) == 4,
                "Bastion can coexist with vanilla Protection on the same armor piece.");
        float reduced = BastionEnchantment.reduceDamage(player, 10.0F);
        helper.assertTrue(Math.abs(reduced - 9.0F) < 0.001F,
                "Bastion IV provides 10% additional reduction after vanilla mitigation.");
        helper.assertTrue(BastionEnchantment.regenerationDurationTicks(4) == 100
                        && BastionEnchantment.REGENERATION_COOLDOWN_TICKS == 160,
                "Bastion IV grants Regeneration I for five seconds with an eight-second cooldown.");
        helper.succeed();
    }

@GameTest
    public void broadworkUsesAnExactlyNineBlockThreeByThreePlane(GameTestHelper helper) {
        var area = BroadworkArea.collect(new net.minecraft.core.BlockPos(0, 0, 0), 0.0F, 0.0F,
                BroadworkOrientationMode.HORIZONTAL, net.minecraft.core.Direction.UP);
        helper.assertTrue(area.size() == 9, "Broadwork selects exactly 9 blocks in a 3x3 plane.");
        helper.assertTrue(area.contains(new net.minecraft.core.BlockPos(-1, 0, -1))
                        && area.contains(new net.minecraft.core.BlockPos(1, 0, 1))
                        && !area.contains(new net.minecraft.core.BlockPos(-2, 0, 0))
                        && !area.contains(new net.minecraft.core.BlockPos(2, 0, 0)),
                "Broadwork reaches one block in each direction and never exceeds the 3x3 plane.");
        helper.succeed();
    }

    @GameTest
    public void smartMineSelectorHasItsConfiguredBlockTag(GameTestHelper helper) {
        helper.assertTrue(SmartMineSelectorService.isEligible(net.minecraft.world.level.block.Blocks.GRANITE.defaultBlockState()),
                "Granite is eligible for Smart Mine Selector.");
        helper.assertTrue(SmartMineSelectorService.isEligible(net.minecraft.world.level.block.Blocks.GRAVEL.defaultBlockState()),
                "Gravel is eligible for Smart Mine Selector.");
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
