package com.usuup.arcanevault;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.minecraft.client.renderer.entity.EntityRenderers;

public final class ArcaneVaultClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        EntityModelLayerRegistry.registerModelLayer(StrangerModel.LAYER_LOCATION, StrangerModel::createBodyLayer);
        EntityRenderers.register(StrangerBossContent.THE_STRANGER, StrangerRenderer::new);
        ParryParticleClient.register();
        GroundItemClumpClientNetworking.register();
        GroundItemClumpRenderer.register();
        LeylineClientNetworking.register();
        LeylineClientInput.register();
        OathstrikeClientInput.register();
        OathstrikeClientNetworking.register();
        GlowcapClientNetworking.register();
        GlowcapClientInput.register();
        EcholocatorClientNetworking.register();
        OathvolleyClientNetworking.register();
        OathvolleyClientInput.register();
        SmartMineSelectorClientNetworking.register();
        SmartMineSelectorClientInput.register();
        BroadworkClientNetworking.register();
        BroadworkClientInput.register();
        ToolTalentPreviewClientNetworking.register();
        ToolTalentPreviewRenderer.register();
        OathstrikeHud.register();
        OathvolleyHud.register();
        LeylineHud.register();
        QuarryHud.register();
        EcholocatorHud.register();
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            OathstrikeHudState.clear();
            GroundItemClumpClientCache.clear();
            OathvolleyHudState.clear();
            SmartMineSelectorClientState.clear();
            BroadworkClientState.clear();
            ToolTalentPreviewClientState.clear();
            GlowcapClientState.clear();
            EcholocatorClientState.clear();
        });
    }
}
