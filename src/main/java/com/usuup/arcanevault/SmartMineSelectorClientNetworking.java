package com.usuup.arcanevault;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class SmartMineSelectorClientNetworking {
    private SmartMineSelectorClientNetworking() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                SmartMineSelectorStatePayload.TYPE,
                (payload, context) -> SmartMineSelectorClientState.setEnabled(payload.enabled()));
    }
}
