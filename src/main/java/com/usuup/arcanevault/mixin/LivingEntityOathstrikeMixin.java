package com.usuup.arcanevault.mixin;
import com.usuup.arcanevault.OathstrikeService;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
@Mixin(LivingEntity.class)
public abstract class LivingEntityOathstrikeMixin {
 @ModifyVariable(method="hurtServer",at=@At("HEAD"),argsOnly=true,ordinal=0)
 private float arcanevault$applyStrikeCritical(float damage,@Local(argsOnly=true) ServerLevel level,@Local(argsOnly=true) DamageSource source){
  float mitigated=OathstrikeService.applyFallDamageMitigation((LivingEntity)(Object)this,source,damage);
  return OathstrikeService.applyStrikeCritical((LivingEntity)(Object)this,level,source,mitigated);
 }
}
