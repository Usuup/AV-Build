package com.usuup.arcanevault;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class UtilityTalentProgressClientNetworking {
    private UtilityTalentProgressClientNetworking() {}
    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(UtilityTalentProgressPayload.TYPE,
                (payload, context) -> UtilityTalentProgressClientState.set(payload));
    }
}
