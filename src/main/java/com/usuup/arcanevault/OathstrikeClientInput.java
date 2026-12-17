package com.usuup.arcanevault;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
public final class OathstrikeClientInput {
 public static final KeyMapping.Category OATHSTRIKE_CATEGORY=KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,"oathstrike"));
 private static KeyMapping parryKey; private static KeyMapping lungeKey; private static boolean lungeHandledByAttackMixin; private static boolean parryHeldSent; private static int parryHeartbeatTicks;
 private OathstrikeClientInput(){}
 public static void register(){
  parryKey=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.arcanevault.oathstrike_parry",InputConstants.Type.KEYBOARD,InputConstants.KEY_G,OATHSTRIKE_CATEGORY));
  lungeKey=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.arcanevault.oathstrike_lunge",InputConstants.Type.MOUSE,InputConstants.MOUSE_BUTTON_LEFT,OATHSTRIKE_CATEGORY));
  ClientTickEvents.END_CLIENT_TICK.register(client->{boolean parryDown=client.player!=null&&client.level!=null&&client.gui!=null&&client.gui.screen()==null&&parryKey.isDown();if(parryDown&&ClientPlayNetworking.canSend(OathstrikeParryPayload.TYPE)){parryHeartbeatTicks++;if(!parryHeldSent||parryHeartbeatTicks>=10){ClientPlayNetworking.send(new OathstrikeParryPayload(true));parryHeartbeatTicks=0;}parryHeldSent=true;}else if(parryHeldSent&&ClientPlayNetworking.canSend(OathstrikeParryPayload.TYPE)){ClientPlayNetworking.send(new OathstrikeParryPayload(false));parryHeldSent=false;parryHeartbeatTicks=0;}
  boolean handledByAttackMixin=lungeHandledByAttackMixin;
  lungeHandledByAttackMixin=false;
  while(lungeKey.consumeClick()){
   if(isLungeBoundToLeftClick()){
    if(!handledByAttackMixin)requestLunge();
    handledByAttackMixin=true;
    continue;
   }
   if(client.gui!=null&&client.gui.screen()==null&&client.player!=null&&client.level!=null&&client.hitResult!=null
     &&(client.hitResult.getType()==net.minecraft.world.phys.HitResult.Type.MISS||client.hitResult.getType()==net.minecraft.world.phys.HitResult.Type.ENTITY))requestLunge();
  }});
 }
 public static boolean isLungeBoundToLeftClick(){return lungeKey!=null&&lungeKey.matches(InputConstants.Type.MOUSE.getOrCreate(InputConstants.MOUSE_BUTTON_LEFT));}
 public static boolean shouldUseParryPose(Minecraft client){return client.player!=null&&client.level!=null&&client.gui!=null&&client.gui.screen()==null&&parryKey!=null&&parryKey.isDown();}
 public static void requestLungeFromLeftClick(){lungeHandledByAttackMixin=true;requestLunge();}
 public static void requestLunge(){
  Minecraft client=Minecraft.getInstance();
  if(client.gui!=null&&client.gui.screen()==null&&client.player!=null&&client.level!=null&&client.hitResult!=null
    &&(client.hitResult.getType()==net.minecraft.world.phys.HitResult.Type.MISS||client.hitResult.getType()==net.minecraft.world.phys.HitResult.Type.ENTITY)
    &&!client.player.isFallFlying()&&OathstrikeEnchantment.getLevel(client.player.getMainHandItem())>=3
    &&ClientPlayNetworking.canSend(OathstrikeLungePayload.TYPE))ClientPlayNetworking.send(new OathstrikeLungePayload(true));
 }
}
