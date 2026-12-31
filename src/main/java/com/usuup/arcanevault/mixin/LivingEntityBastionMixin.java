package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.BastionEnchantment;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Mixin(LivingEntity.class)
public abstract class LivingEntityBastionMixin {
    @Unique private float arcanevault$pendingBastionPrevented;
    @Unique private int arcanevault$pendingBastionLevel;
    @Unique private static final Map<UUID, Long> ARCANEVAULT_BASTION_REGEN_COOLDOWNS = new HashMap<>();

    @ModifyVariable(
            method = "actuallyHurt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)V",
            at = @At(value = "STORE", ordinal = 1),
            ordinal = 0)
    private float arcanevault$applyBastionAfterVanillaMitigation(float damage) {
        LivingEntity entity = (LivingEntity) (Object) this;
        int level = BastionEnchantment.getHighestArmorLevel(entity);
        float reduced = BastionEnchantment.reduceAmount(damage, level);
        this.arcanevault$pendingBastionLevel = level;
        this.arcanevault$pendingBastionPrevented = BastionEnchantment.preventedDamage(damage, reduced);
        return reduced;
    }

    @Inject(
            method = "actuallyHurt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)V",
            at = @At("RETURN"))
    private void arcanevault$applyBastionRegeneration(ServerLevel level, DamageSource source,
                                                       float damage, CallbackInfo ci) {
        float prevented = this.arcanevault$pendingBastionPrevented;
        int bastionLevel = this.arcanevault$pendingBastionLevel;
        this.arcanevault$pendingBastionPrevented = 0.0F;
        this.arcanevault$pendingBastionLevel = 0;

        LivingEntity entity = (LivingEntity) (Object) this;
        if (!entity.isAlive() || bastionLevel <= 0 || !BastionEnchantment.shouldTriggerRegeneration(prevented)) return;

        long now = level.getGameTime();
        long cooldownUntil = ARCANEVAULT_BASTION_REGEN_COOLDOWNS.getOrDefault(entity.getUUID(), Long.MIN_VALUE);
        if (now < cooldownUntil) return;

        int duration = BastionEnchantment.regenerationDurationTicks(bastionLevel);
        if (duration <= 0) return;
        entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, duration, 0, false, true, true));
        ARCANEVAULT_BASTION_REGEN_COOLDOWNS.put(entity.getUUID(), now + BastionEnchantment.REGENERATION_COOLDOWN_TICKS);

        if (ARCANEVAULT_BASTION_REGEN_COOLDOWNS.size() > 1024) {
            ARCANEVAULT_BASTION_REGEN_COOLDOWNS.entrySet().removeIf(entry -> entry.getValue() <= now);
        }
    }
}
