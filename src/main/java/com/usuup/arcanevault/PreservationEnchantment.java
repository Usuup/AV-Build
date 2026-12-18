package com.usuup.arcanevault;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Universal server-authoritative Shield support for Preservation I-V. */
public final class PreservationEnchantment {
    public static final ResourceKey<Enchantment> PRESERVATION_KEY = ResourceKey.create(
            Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "preservation"));
    private static final ResourceKey<Enchantment> PRESERVATION = PRESERVATION_KEY;
    private static final int EFFECT_DURATION_TICKS = 40;
    private static final int SPEED_REFRESH_THRESHOLD_TICKS = EFFECT_DURATION_TICKS / 2;

    private PreservationEnchantment() {}

    public static void register() {}

    /** Called from the LivingEntity tick mixin, so mobs and players share one path. */
    public static void tickEntity(LivingEntity entity) {
        if (entity == null || entity.isRemoved() || !entity.isAlive() || entity.level().isClientSide()
                || !entity.isUsingItem()) return;
        ItemStack activeStack = entity.getUseItem();
        if (getPreservationLevel(activeStack) <= 0) return;
        refreshUnlessStronger(entity, MobEffects.SPEED, 0);
    }

    static void tickPlayer(net.minecraft.server.level.ServerPlayer player) {
        tickEntity(player);
    }

    public static void onSuccessfulBlock(LivingEntity defender, DamageSource source) {
        if (defender == null || defender.isRemoved()) return;
        ItemStack blockingStack = defender.getUseItem();
        applyForSuccessfulBlock(defender, blockingStack);
        if (!(defender.level() instanceof ServerLevel level) || getPreservationLevel(blockingStack) <= 0
                || source == null || !(source.getEntity() instanceof LivingEntity attacker)
                || attacker == defender || !attacker.isAlive()) return;
        Holder<Enchantment> thorns = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.THORNS);
        int thornsLevel = blockingStack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY)
                .getLevel(thorns);
        if (thornsLevel <= 0) return;
        float reflectedDamage = 1.0F + defender.getRandom().nextInt(Math.max(1, thornsLevel * 2));
        attacker.hurtServer(level, defender.damageSources().thorns(defender), reflectedDamage);
    }

    static void onSuccessfulBlock(net.minecraft.server.level.ServerPlayer player) {
        onSuccessfulBlock(player, null);
    }

    static void applyForSuccessfulBlock(LivingEntity defender, ItemStack blockingStack) {
        if (defender == null || defender.isRemoved()) return;
        int level = getPreservationLevel(blockingStack);
        if (level <= 0) return;
        int amplifier = level - 1;
        refreshUnlessStronger(defender, MobEffects.RESISTANCE, amplifier);
        refreshUnlessStronger(defender, MobEffects.ABSORPTION, amplifier);
    }

    static int getPreservationLevel(ItemStack shield) {
        if (shield == null || shield.isEmpty() || !shield.is(Items.SHIELD)) return 0;
        ItemEnchantments enchantments = shield.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (Holder<Enchantment> holder : enchantments.keySet()) {
            if (holder.is(PRESERVATION)) return Math.min(5, enchantments.getLevel(holder));
        }
        return 0;
    }

    private static void refreshUnlessStronger(LivingEntity entity, Holder<MobEffect> effect, int amplifier) {
        MobEffectInstance current = entity.getEffect(effect);
        if (current != null && (current.getAmplifier() > amplifier
                || (current.getAmplifier() == amplifier && current.getDuration() > EFFECT_DURATION_TICKS))) return;
        if (current != null) entity.removeEffect(effect);
        entity.addEffect(new MobEffectInstance(effect, EFFECT_DURATION_TICKS, amplifier));
    }
}
