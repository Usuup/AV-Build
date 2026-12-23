package com.usuup.arcanevault;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class ToolTalentPreviewClientNetworking {
    private ToolTalentPreviewClientNetworking() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(
                ToolTalentPreviewPayload.TYPE,
                (payload, context) -> ToolTalentPreviewClientState.update(payload)
        );
    }
}
