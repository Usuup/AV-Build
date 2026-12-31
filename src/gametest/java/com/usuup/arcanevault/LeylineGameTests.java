package com.usuup.arcanevault;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Blocks;

public final class LeylineGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void leylineLevelsReplaceWellspringXpMultipliers(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Holder<Enchantment> leyline = player.level().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(LeylineEnchantment.KEY);

        helper.assertTrue(LeylineEnchantment.applyPlayerExperienceMultiplier(player, 10) == 10
                        && LeylineEnchantment.applyLeylineOrbMultiplier(player, 10) == 10,
                "Without Leyline, XP awards remain unchanged.");

        for (int level = 1; level <= 3; level++) {
            ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
            ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
            enchantments.set(leyline, level);
            tool.set(DataComponents.ENCHANTMENTS, enchantments.toImmutable());
            player.getInventory().setItem(0, tool);
            int playerMultiplier = 1 + level;
            int orbMultiplier = 1 + (2 * level);
            helper.assertTrue(LeylineEnchantment.applyPlayerExperienceMultiplier(player, 10) == 10 * playerMultiplier,
                    "Leyline " + level + " must preserve the former Wellspring player XP multiplier.");
            helper.assertTrue(LeylineEnchantment.applyLeylineOrbMultiplier(player, 10) == 10 * orbMultiplier,
                    "Leyline " + level + " must preserve the former Wellspring orb accounting multiplier.");
        }
        helper.succeed();
    }

    @GameTest
    public void leylineRepairNoLongerNeedsWellspringOrAlveusUnlocks(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos anvilPos = helper.absolutePos(new BlockPos(3, 2, 3));
        player.setPos(anvilPos.getX() + 0.5D, anvilPos.getY(), anvilPos.getZ() + 3.0D);
        player.setShiftKeyDown(true);
        player.level().setBlock(anvilPos, Blocks.ANVIL.defaultBlockState(), 3);

        Holder<Enchantment> leyline = player.level().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(LeylineEnchantment.KEY);
        ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchantments.set(leyline, 1);
        tool.set(DataComponents.ENCHANTMENTS, enchantments.toImmutable());
        tool.setDamageValue(100);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);

        int capacity = LeylineEnchantment.getCapacity(player);
        LeylineSavedData.get(player.level().getServer()).recordExperience(player.getUUID(), 15, capacity);
        helper.assertTrue(LeylineSavedData.get(player.level().getServer()).getBalance(player.getUUID()).bank() == 1,
                "The Leyline XP bank must have one repair unit available.");

        AlveusRepairService.begin(player, anvilPos);
        helper.assertTrue(tool.getDamageValue() == 68,
                "Leyline I on the held tool repairs one unit at an anvil without Wellspring or Alveus unlocks.");
        helper.assertTrue(LeylineSavedData.get(player.level().getServer()).getBalance(player.getUUID()).bank() == 0,
                "The repair consumes one Leyline XP from the shared bank.");
        AlveusRepairService.release(player);
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(String methodName, GameTestHelper helper) throws ReflectiveOperationException {
        var method = getClass().getDeclaredMethod(methodName, GameTestHelper.class);
        method.invoke(this, helper);
    }
}
