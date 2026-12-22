package com.usuup.arcanevault;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
public final class EcholocatorClientNetworking {
    private EcholocatorClientNetworking(){}
    public static void register(){ClientPlayNetworking.registerGlobalReceiver(EcholocatorSyncPayload.TYPE,(p,c)->EcholocatorClientState.update(p));}
}
