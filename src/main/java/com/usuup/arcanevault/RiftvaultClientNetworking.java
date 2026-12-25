package com.usuup.arcanevault;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class RiftvaultClientNetworking {
    private RiftvaultClientNetworking() {}
    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(RiftvaultMenuDataPayload.TYPE,
                (payload, context) -> RiftvaultClientState.setCapacity(payload.capacity()));
    }
}
