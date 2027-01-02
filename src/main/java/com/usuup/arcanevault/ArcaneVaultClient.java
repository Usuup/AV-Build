package com.usuup.arcanevault;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.renderer.entity.EntityRenderers;

public final class ArcaneVaultClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        ModelLayerRegistry.registerModelLayer(StrangerModel.LAYER_LOCATION, StrangerModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(StrangerGlowModel.HEAD_LAYER, StrangerGlowModel::createHeadLayer);
        ModelLayerRegistry.registerModelLayer(StrangerGlowModel.ORBIT_1_LAYER, () -> StrangerGlowModel.createOrbitLayer(0));
        ModelLayerRegistry.registerModelLayer(StrangerGlowModel.ORBIT_2_LAYER, () -> StrangerGlowModel.createOrbitLayer(1));
        ModelLayerRegistry.registerModelLayer(StrangerGlowModel.ORBIT_3_LAYER, () -> StrangerGlowModel.createOrbitLayer(2));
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
