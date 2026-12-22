package com.usuup.arcanevault;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
public final class GlowcapClientNetworking {
    private GlowcapClientNetworking() {}
    public static void register() { ClientPlayNetworking.registerGlobalReceiver(GlowcapStatePayload.TYPE,(payload,context)->GlowcapClientState.setActive(payload.active())); }
}
