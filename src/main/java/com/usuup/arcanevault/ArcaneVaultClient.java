package com.usuup.arcanevault;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.renderer.BuiltInClientRegistries;
import net.minecraft.client.renderer.ClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;

public final class ArcaneVaultClient implements ClientModInitializer {
    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void onInitializeClient() {
        ResourceKey<EntityRendererProvider<?>> strangerRendererKey = ResourceKey.create(
                ClientRegistries.ENTITY_RENDERER,
                BuiltInRegistries.ENTITY_TYPE.getKey(StrangerBossContent.THE_STRANGER)
        );
        EntityRendererProvider<StrangerEntity> strangerRenderer =
                context -> (EntityRenderer) new ZombieRenderer(context);
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, strangerRendererKey, strangerRenderer);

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
