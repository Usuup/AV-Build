package com.usuup.arcanevault.mixin;
import com.usuup.arcanevault.OathstrikeClientInput;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(AvatarRenderer.class)
public abstract class PlayerRendererOathstrikeParryMixin {
 @Inject(method="extractRenderState",at=@At("TAIL"))
 private void arcanevault$pose(Avatar avatar,AvatarRenderState state,float tick,CallbackInfo ci){
  Minecraft client=Minecraft.getInstance();
  if(avatar instanceof AbstractClientPlayer player&&player==client.player&&OathstrikeClientInput.shouldUseParryPose(client)){
   if(player.getMainArm()==HumanoidArm.RIGHT)state.rightArmPose=HumanoidModel.ArmPose.BLOCK;
   else state.leftArmPose=HumanoidModel.ArmPose.BLOCK;
  }
 }
}
