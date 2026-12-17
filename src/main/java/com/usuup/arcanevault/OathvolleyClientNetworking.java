package com.usuup.arcanevault;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
public final class OathvolleyClientNetworking {
 private OathvolleyClientNetworking(){}
 public static void register(){ClientPlayNetworking.registerGlobalReceiver(OathvolleyHudSyncPayload.TYPE,(payload,context)->OathvolleyHudState.update(payload));}
}
