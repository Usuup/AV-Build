package com.usuup.arcanevault;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * Bastion is no longer an enchantment of its own.
 * Its passive defensive effect is derived from vanilla Protection levels.
 */
public final class BastionEnchantment {
    public static final int MAX_LEVEL = 5;
    private static final float[] RATES = {0.0F, 0.25F, 0.30F, 0.45F, 0.55F, 0.75F};

    private BastionEnchantment() {}

    /** Reads the vanilla Protection enchantment from an armor piece. */
    public static int getLevel(ItemStack stack) {
        return ArcaneVaultEnchantmentLevels.getLevel(stack, Enchantments.PROTECTION);
    }

    public static float rate(int level) {
        return level >= 1 && level <= MAX_LEVEL ? RATES[level] : 0.0F;
    }

    public static float reduceAmount(float damage, int level) {
        if (!Float.isFinite(damage) || damage <= 0.0F) return damage;
        return damage * (1.0F - rate(level));
    }

    public static int getHighestArmorLevel(net.minecraft.world.entity.LivingEntity entity) {
        if (entity == null) return 0;
        int level = 0;
        for (net.minecraft.world.entity.EquipmentSlot slot : new net.minecraft.world.entity.EquipmentSlot[]{
                net.minecraft.world.entity.EquipmentSlot.HEAD,
                net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS,
                net.minecraft.world.entity.EquipmentSlot.FEET}) {
            level = Math.max(level, getLevel(entity.getItemBySlot(slot)));
        }
        return level;
    }

    public static float reduceDamage(net.minecraft.world.entity.LivingEntity entity, float damage) {
        if (!(entity instanceof net.minecraft.server.level.ServerPlayer)) return damage;
        int level = getHighestArmorLevel(entity);
        return level <= 0 ? damage : reduceAmount(damage, level);
    }

    public static float healingFor(float originalDamage, float reducedDamage, int level) {
        float prevented = Math.max(0.0F, originalDamage - reducedDamage);
        if (prevented < 1.0F || rate(level) <= 0.0F) return 0.0F;
        return (float) Math.ceil(prevented * rate(level));
    }
}
