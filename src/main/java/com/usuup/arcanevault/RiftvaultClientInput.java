package com.usuup.arcanevault;

import com.mojang.blaze3d.platform.InputConstants;
import com.usuup.arcanevault.mixin.ScreenAccessor;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

public final class RiftvaultClientInput {
    private static final KeyMapping.Category CATEGORY = ArcaneVaultKeyCategories.UTILITY;
    private static KeyMapping openKey;

    private RiftvaultClientInput() {}

    public static void register() {
        openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.arcanevault.open_riftvault", InputConstants.Type.KEYBOARD, InputConstants.KEY_E, CATEGORY));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.consumeClick()) {
                if (client.player != null && Minecraft.getInstance().hasControlDown()
                        && ClientPlayNetworking.canSend(RiftvaultOpenPayload.TYPE)) {
                    ClientPlayNetworking.send(new RiftvaultOpenPayload());
                }
            }
        });

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof InventoryScreen) {
                // Keep the tab outside the inventory bounds. The previous
                // centered overlay collided with crafting controls and widgets.
                int x = Math.max(4, scaledWidth / 2 - 88 - 26);
                int y = Math.max(4, scaledHeight / 2 - 83);
                ((ScreenAccessor) screen).arcanevault$addRenderableWidget(
                        Button.builder(Component.literal("RV"), button -> {
                                    if (ClientPlayNetworking.canSend(RiftvaultOpenPayload.TYPE)) {
                                        ClientPlayNetworking.send(new RiftvaultOpenPayload());
                                    }
                                })
                                .bounds(x, y, 22, 20)
                                .build());
            }
        });
    }
}
