package com.usuup.arcanevault.mixin;
import com.usuup.arcanevault.OathstrikeClientInput;
import com.usuup.arcanevault.OathstrikeEnchantment;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(Minecraft.class) public abstract class MinecraftOathstrikeLungeMixin {
 @Inject(method="startAttack",at=@At("HEAD"),cancellable=true) private void arcanevault$lungeOnAirClick(CallbackInfoReturnable<Boolean> cir){
  Minecraft c=(Minecraft)(Object)this;
  if(c.player!=null&&c.hitResult!=null&&c.hitResult.getType()==HitResult.Type.MISS&&OathstrikeEnchantment.getLevel(c.player.getMainHandItem())>=3){OathstrikeClientInput.requestLunge();cir.setReturnValue(false);}
 }
}
