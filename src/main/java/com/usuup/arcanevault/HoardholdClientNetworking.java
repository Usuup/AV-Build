package com.usuup.arcanevault;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class HoardholdClientNetworking {
    private HoardholdClientNetworking() {}
    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(HoardholdProgressPayload.TYPE,
                (payload, context) -> HoardholdClientState.set(payload));
        ClientPlayNetworking.registerGlobalReceiver(HoardholdInventoryPayload.TYPE,
                (payload, context) -> HoardholdClientState.setInventory(payload));
    }
}
