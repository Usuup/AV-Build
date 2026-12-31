package com.usuup.arcanevault;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.gui.screens.MenuScreens;

public final class ArcaneVaultClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        MenuScreens.register(EnchantmentUpgradeMenu.TYPE, EnchantmentUpgradeScreen::new);
        EnchantmentUpgradeClientInput.register();
        OathboundQuestClientNetworking.register();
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
        ToolTalentPreviewClientNetworking.register();
        BroadworkClientNetworking.register();
        ToolTalentPreviewRenderer.register();

        OathstrikeHud.register();
        OathvolleyHud.register();
        LeylineHud.register();
        QuarryHud.register();
        EcholocatorHud.register();

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            OathstrikeHudState.clear();
            OathboundQuestClientState.clear();
            GroundItemClumpClientCache.clear();
            OathvolleyHudState.clear();
            ToolTalentPreviewClientState.clear();
            BroadworkClientState.clear();
            GlowcapClientState.clear();
            EcholocatorClientState.clear();
        });

    }
}
