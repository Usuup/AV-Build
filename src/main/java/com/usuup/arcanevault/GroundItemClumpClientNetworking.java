package com.usuup.arcanevault;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.world.entity.item.ItemEntity;

public final class GroundItemClumpClientNetworking {
    private GroundItemClumpClientNetworking() {}

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(GroundItemClumpTotalPayload.TYPE,
                (payload, context) -> GroundItemClumpClientCache.update(payload.entityId(), payload.totalCount()));
        ClientEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (entity instanceof ItemEntity item) GroundItemClumpClientCache.remove(item.getId());
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> GroundItemClumpClientCache.clear());
    }
}
