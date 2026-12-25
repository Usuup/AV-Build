package com.usuup.arcanevault;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.lang.reflect.Method;
import java.util.List;

public final class HoardholdGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void riftvaultCapacityUsesNineSlotsPerTalentLevel(GameTestHelper h) {
        int[] expected = {0, 9, 18, 27, 36, 45, 54, 63};
        for (int level = 0; level <= 7; level++) {
            h.assertTrue(RiftvaultService.capacityForLevel(level) == expected[level],
                    "Riftvault capacity must be nine slots per unlocked level");
        }
        h.succeed();
    }

    @GameTest
    public void riftvaultMigratesLegacyDrawersIntoVanillaStacksWithoutLoss(GameTestHelper h) {
        ItemStack named = new ItemStack(Items.GLASS);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Legacy glass"));
        RiftvaultPlayerData migrated = RiftvaultService.migrateForGameTest(List.of(
                new HoardholdPlayerData.Drawer(named, 130),
                new HoardholdPlayerData.Drawer(new ItemStack(Items.ENDER_PEARL), 33)), 1);
        h.assertTrue(migrated.itemCount() == 163, "Migration must preserve every legacy item");
        h.assertTrue(migrated.slots().stream().filter(stack -> !stack.isEmpty())
                        .allMatch(stack -> stack.getCount() >= 1 && stack.getCount() <= stack.getMaxStackSize()),
                "Every migrated stack must remain within its vanilla max stack size");
        h.assertTrue(migrated.slots().stream().filter(stack -> !stack.isEmpty())
                        .anyMatch(stack -> stack.has(DataComponents.CUSTOM_NAME)),
                "Migration must preserve exact ItemStack components");
        h.assertTrue(migrated.slots().size() >= 9, "Level I must initialize at least nine slots");
        h.succeed();
    }

    @GameTest
    public void riftvaultMigrationPreservesContentsAboveUnlockedCapacity(GameTestHelper h) {
        RiftvaultPlayerData migrated = RiftvaultService.migrateForGameTest(List.of(
                new HoardholdPlayerData.Drawer(new ItemStack(Items.DIAMOND), 2048)), 1);
        h.assertTrue(migrated.itemCount() == 2048,
                "Legacy contents must not be truncated when they exceed current slot capacity");
        h.assertTrue(migrated.slots().size() > RiftvaultService.capacityForLevel(1),
                "All legacy stack fragments must remain represented in persistent slot data");
        h.succeed();
    }

    @GameTest
    public void groundItemClumpsRemainIndependentOfRiftvaultProgression(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
        ItemEntity first = new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(),
                new ItemStack(Items.DIAMOND, 64));
        level.addFreshEntity(first);
        for (int i = 0; i < 8; i++) {
            level.addFreshEntity(new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(),
                    new ItemStack(Items.DIAMOND, 64)));
        }
        GroundItemClumpService.mergeNearbyForGameTest(first);
        h.assertTrue(GroundItemClumpService.totalCountForGameTest(first) == 512,
                "Ground Item Clumps must retain their 512-item cap without a storage talent");
        h.assertTrue(first.getItem().getCount() >= 1 && first.getItem().getCount() <= first.getItem().getMaxStackSize(),
                "Visible ground stacks must remain vanilla-valid");
        h.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}