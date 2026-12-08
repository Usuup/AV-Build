package com.usuup.arcanevault;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class LeylineClientNetworking {
    private LeylineClientNetworking() {
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                LeylineSyncPayload.TYPE,
                (payload, context) -> LeylineHudState.update(payload)
        );
        ClientPlayNetworking.registerGlobalReceiver(
                LeylineFlexSyncPayload.TYPE,
                (payload, context) -> LeylineItemFlexState.update(payload.itemIds())
        );
    }
}
