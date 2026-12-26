package com.usuup.arcanevault;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
public final class DungeonResetClientNetworking {
    private DungeonResetClientNetworking() { }
    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(DungeonResetHudSyncPayload.TYPE,
                (payload, context) -> DungeonResetHudState.update(payload));
    }
}
