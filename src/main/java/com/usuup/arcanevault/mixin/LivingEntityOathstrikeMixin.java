package com.usuup.arcanevault.mixin;
import com.usuup.arcanevault.OathstrikeService;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(LivingEntity.class)
public abstract class LivingEntityOathstrikeMixin {
 @Inject(method="causeFallDamage",at=@At("HEAD"),cancellable=true)
 private void arcanevault$ignoreSafeLungeFalls(double fallDistance,float damageModifier,DamageSource source,CallbackInfoReturnable<Boolean> cir){
  if(OathstrikeService.shouldSuppressLungeFallDamage((LivingEntity)(Object)this,source,fallDistance))cir.setReturnValue(false);
 }
 @ModifyVariable(method="causeFallDamage",at=@At("HEAD"),argsOnly=true,ordinal=0)
 private double arcanevault$useOriginBasedLungeFallDistance(double fallDistance){
  return OathstrikeService.getEffectiveLungeFallDistance((LivingEntity)(Object)this,fallDistance);
 }
 @ModifyVariable(method="hurtServer",at=@At("HEAD"),argsOnly=true,ordinal=0)
 private float arcanevault$applyStrikeCritical(float damage,@Local(argsOnly=true) ServerLevel level,@Local(argsOnly=true) DamageSource source){
  LivingEntity target=(LivingEntity)(Object)this;
  float mitigated=OathstrikeService.applyFallDamageMitigation(target,source,damage);
  float criticalDamage=OathstrikeService.applyStrikeCritical(target,level,source,mitigated);
  return OathstrikeService.applyParryCounterAttack(target,source,OathstrikeService.applyParryVulnerability(target,criticalDamage));
 }
}