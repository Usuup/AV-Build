package com.usuup.arcanevault;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class BroadworkClientNetworking {
    private BroadworkClientNetworking() {}
    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(BroadworkStatePayload.TYPE,
                (payload, context) -> BroadworkClientState.setState(payload.enabled(), payload.orientationMode()));
    }
}
