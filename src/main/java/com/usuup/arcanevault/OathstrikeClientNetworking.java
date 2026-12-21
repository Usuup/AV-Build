package com.usuup.arcanevault;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class OathstrikeClientNetworking {
    private OathstrikeClientNetworking() {
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                SamsaraStatusSyncPayload.TYPE,
                (payload, context) -> SamsaraClientState.update(payload)
        );
        ClientPlayNetworking.registerGlobalReceiver(
                OathstrikeHudSyncPayload.TYPE,
                (payload, context) -> OathstrikeHudState.update(payload)
        );
        ClientPlayNetworking.registerGlobalReceiver(
                OathstrikeQuestSyncPayload.TYPE,
                (payload, context) -> OathstrikeQuestClientState.update(payload)
        );
    }
}
