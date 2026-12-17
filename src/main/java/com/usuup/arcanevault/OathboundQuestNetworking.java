package com.usuup.arcanevault;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
public final class OathboundQuestNetworking {
 private OathboundQuestNetworking(){}
 public static void register(){PayloadTypeRegistry.clientboundPlay().register(OathboundQuestSyncPayload.TYPE,OathboundQuestSyncPayload.CODEC);}
}
