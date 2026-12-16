package com.usuup.arcanevault;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
public final class OathboundQuestClientNetworking {
 private OathboundQuestClientNetworking(){}
 public static void register(){ClientPlayNetworking.registerGlobalReceiver(OathboundQuestSyncPayload.TYPE,(payload,context)->OathboundQuestClientState.update(payload));}
}
