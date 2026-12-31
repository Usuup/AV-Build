package com.usuup.arcanevault;

import java.lang.reflect.Method;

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

        ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchantments.set(leyline, 1);
        tool.set(DataComponents.ENCHANTMENTS, enchantments.toImmutable());
        player.getInventory().setItem(0, tool);
        helper.assertTrue(LeylineEnchantment.applyPlayerExperienceMultiplier(player, 10) == 20,
                "Leyline I applies the former Wellspring I player XP multiplier (2x).");
        helper.assertTrue(LeylineEnchantment.applyLeylineOrbMultiplier(player, 10) == 30,
                "Leyline I applies the former Wellspring I orb accounting multiplier (3x).");
        helper.assertTrue(LeylineEnchantment.countEligibleStacks(player) == 1
                        && LeylineEnchantment.getCapacity(player) == 2_000,
                "One Leyline-enchanted item contributes one 2,000 XP bank-capacity unit.");
        for (int slot = 1; slot <= 5; slot++) {
            ItemStack extra = new ItemStack(Items.DIAMOND_AXE);
            extra.set(DataComponents.ENCHANTMENTS, enchantments.toImmutable());
            player.getInventory().setItem(slot, extra);
        }
        helper.assertTrue(LeylineEnchantment.countEligibleStacks(player) == 6
                        && LeylineEnchantment.getCapacity(player) == 64_000,
                "Leyline bank capacity continues doubling beyond five enchanted inventory items.");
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
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
