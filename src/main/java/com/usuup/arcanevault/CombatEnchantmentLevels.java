package com.usuup.arcanevault;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Shared lookup helpers for the split combat enchantments. */
public final class CombatEnchantmentLevels {
    private CombatEnchantmentLevels() { }

    public static int getLevel(ItemStack stack, ResourceKey<Enchantment> key) {
        if (stack == null || stack.isEmpty() || key == null) return 0;
        ItemEnchantments enchantments = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (Holder<Enchantment> holder : enchantments.keySet()) {
            if (holder.is(key)) return enchantments.getLevel(holder);
        }
        return 0;
    }

    public static int getHandLevel(LivingEntity entity, ResourceKey<Enchantment> key) {
        if (entity == null) return 0;
        return Math.max(getLevel(entity.getMainHandItem(), key), getLevel(entity.getOffhandItem(), key));
    }

    public static int getArmorLevel(LivingEntity entity, ResourceKey<Enchantment> key) {
        if (entity == null) return 0;
        int level = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            level = Math.max(level, getLevel(entity.getItemBySlot(slot), key));
        }
        return level;
    }
}
