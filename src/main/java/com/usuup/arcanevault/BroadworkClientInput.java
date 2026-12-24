package com.usuup.arcanevault;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public final class BroadworkClientInput {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "broadwork"));
    private static KeyMapping toggleKey;
    private BroadworkClientInput() {}

    public static void register() {
        // The KeyMapping object owns the live binding, including player remapping in Controls.
        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.arcanevault.broadwork_toggle", InputConstants.Type.KEYBOARD,
                InputConstants.KEY_LALT, CATEGORY));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleKey.consumeClick()) {
                if (client.player == null || client.level == null
                        || client.gui == null || client.gui.screen() != null) continue;
                long window = client.getWindow().getWindow();
                boolean controlDown = InputConstants.isKeyDown(window, InputConstants.KEY_LCONTROL)
                        || InputConstants.isKeyDown(window, InputConstants.KEY_RCONTROL);
                if (controlDown && ClientPlayNetworking.canSend(BroadworkModeCyclePayload.TYPE)) {
                    ClientPlayNetworking.send(new BroadworkModeCyclePayload());
                } else if (!controlDown && ClientPlayNetworking.canSend(BroadworkTogglePayload.TYPE)) {
                    ClientPlayNetworking.send(new BroadworkTogglePayload());
                }
            }
        });
    }
}
