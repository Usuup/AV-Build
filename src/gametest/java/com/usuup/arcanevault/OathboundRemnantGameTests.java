package com.usuup.arcanevault;

import java.lang.reflect.Method;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.gametest.framework.GameTestHelper;

public final class OathboundRemnantGameTests implements CustomTestMethodInvoker {
    private static ResourceKey<Enchantment> key(String path) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("minecraft", path));
    }

    private static int level(GameTestHelper helper, ItemStack stack, ResourceKey<Enchantment> key) {
        Holder<Enchantment> holder = helper.getLevel().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        return stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).getLevel(holder);
    }

    @GameTest
    public void remnantPityAddsTenPercentAndResetsOnSpawn(GameTestHelper h) {
        h.assertTrue(OathboundRemnantService.getNextSpawnChance(10, false) == 20, "Failure adds ten percentage points");
        h.assertTrue(OathboundRemnantService.getNextSpawnChance(90, false) == 100, "Pity caps at 100 percent");
        h.assertTrue(OathboundRemnantService.getNextSpawnChance(100, false) == 100, "Pity stays capped");
        h.assertTrue(OathboundRemnantService.getNextSpawnChance(70, true) == 10, "Success resets chance to ten percent");
        h.succeed();
    }

    @GameTest
    public void remnantOnlyAttemptsOnFullMoonDays(GameTestHelper h) {
        h.assertTrue(OathboundRemnantService.isFullMoonDay(0), "Day zero is Full Moon");
        h.assertTrue(OathboundRemnantService.isFullMoonDay(8), "Full Moon repeats every eight days");
        h.assertTrue(!OathboundRemnantService.isFullMoonDay(1), "Non-Full-Moon day is excluded");
        h.assertTrue(!OathboundRemnantService.isFullMoonDay(7), "New Moon is excluded");
        h.succeed();
    }

    @GameTest
    public void damagedHeirloomCooldownIsGlobalSevenInGameDays(GameTestHelper h) {
        long next = OathboundRemnantService.getNextDropAvailableGameTime(1_000L);
        h.assertTrue(next == 169_000L, "Global cooldown is exactly 168,000 world ticks");
        h.assertTrue(!OathboundRemnantSavedData.isDropReady(168_999L, next), "Not ready one tick early");
        h.assertTrue(OathboundRemnantSavedData.isDropReady(169_000L, next), "Ready at cooldown expiry");
        h.succeed();
    }

    @GameTest
    public void damagedHeirloomHasDistinctRegistryIdentity(GameTestHelper h) {
        ItemStack damaged = DamagedHeirloomItem.createStack();
        h.assertTrue(damaged.is(DamagedHeirloomItem.INSTANCE), "Uses custom registered item identity");
        h.assertTrue(!damaged.is(Items.ECHO_SHARD), "Is not a vanilla Echo Shard");
        h.assertTrue(DamagedHeirloomItem.isDamagedHeirloom(damaged), "Custom item predicate accepts it");
        h.succeed();
    }

    @GameTest
    public void remnantHasApprovedHealthAndEquipment(GameTestHelper h) {
        Husk husk = EntityTypes.HUSK.create(h.getLevel(), EntitySpawnReason.EVENT);
        if (husk == null) throw new AssertionError("Could not create Husk for Remnant test");
        OathboundRemnantService.prepareRemnant(husk, h.getLevel());
        h.assertTrue(Math.abs(husk.getAttributeValue(Attributes.MAX_HEALTH) - 150.0D) < 0.001D, "Remnant has 150 max health");
        h.assertTrue(OathstrikeEnchantment.getLevel(husk.getMainHandItem()) == 2, "Iron Sword has Oathstrike II");
        h.assertTrue(level(h, husk.getOffhandItem(), key("multishot")) == 1, "Crossbow has Multishot I");
        h.assertTrue(level(h, husk.getOffhandItem(), key("flame")) == 1, "Crossbow has Flame I");
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack armor = husk.getItemBySlot(slot);
            h.assertTrue(level(h, armor, key("protection")) == 5, slot + " has Protection V");
            h.assertTrue(level(h, armor, key("unbreaking")) == 5, slot + " has Unbreaking V");
        }
        h.succeed();
    }

    @GameTest
    public void remnantSwitchesWeaponByTargetDistance(GameTestHelper h) {
        Husk husk = EntityTypes.HUSK.create(h.getLevel(), EntitySpawnReason.EVENT);
        if (husk == null) throw new AssertionError("Could not create Husk for weapon-switch test");
        OathboundRemnantService.prepareRemnant(husk, h.getLevel());
        OathboundRemnantService.selectWeaponForDistance(husk, 12.0D);
        h.assertTrue(husk.getMainHandItem().is(Items.CROSSBOW), "Crossbow selected beyond 7.5 blocks");
        OathboundRemnantService.selectWeaponForDistance(husk, 6.0D);
        h.assertTrue(husk.getMainHandItem().is(Items.IRON_SWORD), "Sword selected at melee range");
        h.succeed();
    }
    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }

}
