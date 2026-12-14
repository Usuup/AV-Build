package com.usuup.arcanevault.mixin;
import com.usuup.arcanevault.OathstrikeService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Player.class)
public abstract class PlayerOathstrikeAttackMixin {
 @Unique private boolean arcanevault$pendingSweep;
 @Inject(method="attack",at=@At("HEAD"))
 private void arcanevault$captureSweep(Entity target,CallbackInfo ci){
  if((Object)this instanceof ServerPlayer p)arcanevault$pendingSweep=OathstrikeService.isSweepCandidate(p,target);
 }
 @Inject(method="attack",at=@At("TAIL"))
 private void arcanevault$recordSwordAttack(Entity target,CallbackInfo ci){
  if((Object)this instanceof ServerPlayer p){OathstrikeService.onNormalSwordAttack(p);if(arcanevault$pendingSweep)OathstrikeService.onVanillaSweepAttack(p);}
  arcanevault$pendingSweep=false;
 }
}
