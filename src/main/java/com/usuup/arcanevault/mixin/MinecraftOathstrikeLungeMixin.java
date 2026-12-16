package com.usuup.arcanevault.mixin;
import com.usuup.arcanevault.OathstrikeClientInput;
import com.usuup.arcanevault.OathstrikeEnchantment;
import com.usuup.arcanevault.OathstrikeService;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(Minecraft.class)
public abstract class MinecraftOathstrikeLungeMixin {
 @Inject(method="startAttack",at=@At("HEAD"),cancellable=true)
 private void arcanevault$lungeOnAirClick(CallbackInfoReturnable<Boolean> cir){
  Minecraft client=(Minecraft)(Object)this;
  if(client.player!=null&&client.hitResult!=null&&(client.hitResult.getType()==HitResult.Type.MISS||client.hitResult.getType()==HitResult.Type.ENTITY)
    &&OathstrikeClientInput.isLungeBoundToLeftClick()
    &&!client.player.isFallFlying()&&OathstrikeEnchantment.getLevel(client.player.getMainHandItem())>=3
    &&!arcanevault$isCloseEntityTarget(client)){
   OathstrikeClientInput.requestLungeFromLeftClick();cir.setReturnValue(false);
  }
 }
 private static boolean arcanevault$isCloseEntityTarget(Minecraft client){
  if(!(client.hitResult instanceof EntityHitResult hit)||client.player==null)return false;
  net.minecraft.world.entity.Entity target=hit.getEntity();
  double surfaceGap=target.distanceTo(client.player)-(target.getBbWidth()+client.player.getBbWidth())*0.5D;
  return OathstrikeService.isLungeTargetTooClose(surfaceGap);
 }
}
