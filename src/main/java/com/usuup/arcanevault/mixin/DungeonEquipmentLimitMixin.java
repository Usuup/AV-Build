package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.DungeonEquipmentService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Applies Dungeon equipment limits before vanilla armor and damage mitigation are resolved. */
@Mixin(LivingEntity.class)
public abstract class DungeonEquipmentLimitMixin {
    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float arcanevault$applyDungeonEquipmentLimits(float damage, ServerLevel level, DamageSource source) {
        return DungeonEquipmentService.scaleDamage((LivingEntity) (Object) this, level, source, damage);
    }
}
