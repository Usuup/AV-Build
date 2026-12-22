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
    public static final float DAMAGE_THRESHOLD = 5.0F;
    private BastionEnchantment() {}
    public static int getLevel(ItemStack stack) { return ArcaneVaultEnchantmentLevels.getLevel(stack, KEY); }
    public static float reduceAmount(float damage) {
        return Float.isFinite(damage) && damage > DAMAGE_THRESHOLD ? damage * 0.5F : damage;
    }
    public static float reduceDamage(LivingEntity entity, float damage) {
        if (!(entity instanceof net.minecraft.server.level.ServerPlayer)
                || getLevel(entity.getItemBySlot(EquipmentSlot.CHEST)) <= 0) return damage;
        return reduceAmount(damage);
    }
    public static float healingFor(float originalDamage, float reducedDamage) {
        float prevented = Math.max(0.0F, originalDamage - reducedDamage);
        return prevented <= 0.0F ? 0.0F : (float)Math.ceil(prevented * 0.5F);
    }
}
