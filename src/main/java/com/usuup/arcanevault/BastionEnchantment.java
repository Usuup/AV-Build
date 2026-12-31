package com.usuup.arcanevault;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
public final class BastionEnchantment {
    public static final ResourceKey<Enchantment> KEY = ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "bastion"));
    public static final int MAX_LEVEL = 5;
    private static final float[] RATES = {0.0F, 0.25F, 0.30F, 0.45F, 0.55F, 0.75F};
    private BastionEnchantment() {}
    public static int getLevel(ItemStack stack) { return ArcaneVaultEnchantmentLevels.getLevel(stack, KEY); }
    public static float rate(int level) { return level >= 1 && level <= MAX_LEVEL ? RATES[level] : 0.0F; }
    public static float reduceAmount(float damage, int level) {
        if (!Float.isFinite(damage) || damage <= 0.0F) return damage;
        return damage * (1.0F - rate(level));
    }
    public static int getHighestArmorLevel(LivingEntity entity) {
        if (entity == null) return 0;
        int level = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            level = Math.max(level, getLevel(entity.getItemBySlot(slot)));
        }
        return level;
    }

    public static float reduceDamage(LivingEntity entity, float damage) {
        if (!(entity instanceof net.minecraft.server.level.ServerPlayer)) return damage;
        int level = getHighestArmorLevel(entity);
        return level <= 0 ? damage : reduceAmount(damage, level);
    }
    public static float healingFor(float originalDamage, float reducedDamage, int level) {
        float prevented = Math.max(0.0F, originalDamage - reducedDamage);
        if (prevented < 1.0F || rate(level) <= 0.0F) return 0.0F;
        return (float)Math.ceil(prevented * rate(level));
    }
}
