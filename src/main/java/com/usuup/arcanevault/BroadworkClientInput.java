package com.usuup.arcanevault;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;

public final class BroadworkClientInput {
    private static final KeyMapping.Category CATEGORY = ArcaneVaultKeyCategories.BROADWORK;
    private static KeyMapping toggleKey;

    private BroadworkClientInput() {}

    public static void register() {
        // Broadwork is an armor enchantment restricted to chestplates.
        // The live KeyMapping remains user-remappable through Controls.
        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.arcanevault.broadwork_toggle", InputConstants.Type.KEYBOARD,
                InputConstants.KEY_V, CATEGORY));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleKey.consumeClick()) {
                if (client.player == null || client.level == null
                        || client.gui == null || client.gui.screen() != null) continue;
                boolean leftControlDown = InputConstants.isKeyDown(InputConstants.KEY_LCONTROL);
                boolean rightControlDown = InputConstants.isKeyDown(InputConstants.KEY_RCONTROL);
                if (BroadworkService.shouldCycleOrientation(leftControlDown, rightControlDown)
                        && ClientPlayNetworking.canSend(BroadworkModeCyclePayload.TYPE)) {
                    ClientPlayNetworking.send(new BroadworkModeCyclePayload());
                } else if (!BroadworkService.shouldCycleOrientation(leftControlDown, rightControlDown)
                        && ClientPlayNetworking.canSend(BroadworkTogglePayload.TYPE)) {
                    ClientPlayNetworking.send(new BroadworkTogglePayload());
                }
            }
        });
    }
}
