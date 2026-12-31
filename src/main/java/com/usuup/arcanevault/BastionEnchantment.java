package com.usuup.arcanevault;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Bastion is an independent armor enchantment that supplements vanilla mitigation. */
public final class BastionEnchantment {
    public static final int MAX_LEVEL = 5;
    public static final int REGENERATION_COOLDOWN_TICKS = 160;
    private static final float[] RATES = {0.0F, 0.04F, 0.06F, 0.08F, 0.10F, 0.12F};
    private static final int[] REGENERATION_DURATIONS = {0, 40, 60, 80, 100, 120};

    private BastionEnchantment() {}

    public static int getLevel(ItemStack stack) {
        return ArcaneVaultEnchantmentLevels.getLevel(stack, CombatEnchantmentKeys.BASTION);
    }

    public static float rate(int level) {
        return level >= 1 && level <= MAX_LEVEL ? RATES[level] : 0.0F;
    }

    public static int regenerationDurationTicks(int level) {
        return level >= 1 && level <= MAX_LEVEL ? REGENERATION_DURATIONS[level] : 0;
    }

    public static boolean shouldTriggerRegeneration(float preventedDamage) {
        return Float.isFinite(preventedDamage) && preventedDamage >= 1.0F;
    }

    public static int getHighestArmorLevel(LivingEntity entity) {
        if (entity == null) return 0;
        int level = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            level = Math.max(level, getLevel(entity.getItemBySlot(slot)));
        }
        return level;
    }

    public static float reduceDamage(LivingEntity entity, float damage) {
        return reduceAmount(damage, getHighestArmorLevel(entity));
    }

    public static float reduceAmount(float damage, int level) {
        if (!Float.isFinite(damage) || damage <= 0.0F) return damage;
        return damage * (1.0F - rate(level));
    }

    public static float preventedDamage(float originalDamage, float reducedDamage) {
        if (!Float.isFinite(originalDamage) || !Float.isFinite(reducedDamage)) return 0.0F;
        return Math.max(0.0F, originalDamage - reducedDamage);
    }
}
