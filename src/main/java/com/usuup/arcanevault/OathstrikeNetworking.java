package com.usuup.arcanevault;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
public final class OathstrikeNetworking {
 private OathstrikeNetworking(){}
 public static void register(){
  PayloadTypeRegistry.clientboundPlay().register(OathstrikeHudSyncPayload.TYPE,OathstrikeHudSyncPayload.CODEC);
  PayloadTypeRegistry.clientboundPlay().register(SamsaraStatusSyncPayload.TYPE,SamsaraStatusSyncPayload.CODEC);
  PayloadTypeRegistry.serverboundPlay().register(OathstrikeParryPayload.TYPE,OathstrikeParryPayload.CODEC);
  PayloadTypeRegistry.serverboundPlay().register(OathstrikeLungePayload.TYPE,OathstrikeLungePayload.CODEC);
  ServerPlayNetworking.registerGlobalReceiver(OathstrikeParryPayload.TYPE,(payload,context)->{if(payload.pressed()) OathstrikeService.requestParry(context.player());});
  ServerPlayNetworking.registerGlobalReceiver(OathstrikeLungePayload.TYPE,(payload,context)->{if(payload.activate()) OathstrikeService.requestLunge(context.player());});
 }
}
